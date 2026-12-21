# SINASC: risco de baixo peso ao nascer

Sistema que ajuda equipes de UBS a priorizar o acompanhamento pré-natal: mostra a faixa de risco de **baixo peso ao nascer** e os fatores que mais pesaram em cada avaliação. Usa dados abertos do SINASC (município de São Paulo).

**[Abrir o sistema](https://sinasc-front.onrender.com)** · **[API (Swagger)](https://sinasc-api.onrender.com/swagger-ui.html)**
(plano gratuito: depois de 15 minutos sem uso, o primeiro acesso pode levar mais de 1 minuto)

![Demonstração: preenchimento do formulário, resultado com a faixa de risco e tela de auditoria](docs/imagens/demo.gif)

*Telas em modo demonstração: os resultados são fictícios e não vêm do modelo.*

- **Modelo:** Random Forest treinado com 96.624 registros de nascimentos.
- **Resultado no teste:** encontra cerca de 74% dos casos de baixo peso (recall), com muitos alarmes falsos: só cerca de 1 em cada 8 alertas é um caso real.
- **Stack:** scikit-learn, FastAPI, Spring Boot, PostgreSQL, Streamlit e Docker.
- **Governança:** perfis de acesso, auditoria, explicação dos fatores e revisão humana, seguindo a LGPD.

> Apoio à priorização. **Não serve para diagnóstico nem triagem clínica** ([limitações](#5-limitações)).

<details>
<summary>Ver as telas em tamanho maior</summary>

**Nova predição**

![Formulário de nova predição com os dados do pré-natal](docs/imagens/nova-predicao.png)

**Resultado**

![Resultado com a faixa de risco, a pontuação e os fatores que mais pesaram](docs/imagens/resultado.png)

**Auditoria**

![Tela de auditoria com o histórico de predições e os pedidos de revisão](docs/imagens/auditoria.png)

</details>

Trabalho Final Integrado de Inteligência Artificial, Governança de Dados e Desenvolvimento Back-end (UNIFSA, Engenharia de Software). Contexto 4, Variante A.

## 1. Problema e usuário

- **Pergunta do modelo:** o bebê nascerá com baixo peso (menos de 2.500 g)?
- **Unidade de análise:** nascido vivo.
- **Usuário:** equipe de saúde da família da UBS e agentes comunitários de saúde.
- **Uso:** priorizar o acompanhamento pré-natal das gestantes com maior risco.
- **Erro mais custoso:** o **falso negativo**. Uma gestante com risco real que o sistema classifica como baixo risco pode deixar de receber o acompanhamento prioritário, e o baixo peso ao nascer está ligado a complicações e à mortalidade neonatal. O falso positivo custa menos: uma consulta ou visita a mais. Por isso o modelo prioriza o **recall** e usa um limiar de decisão baixo (0,43), aceitando muitos falsos positivos.

## 2. Dados e fonte

- **Base:** SINASC — Sistema de Informações sobre Nascidos Vivos, dados abertos da Prefeitura de São Paulo (Secretaria Municipal da Saúde).
- **Ano utilizado:** 2024 (arquivo `DNRE2024.csv`, 120.786 nascidos vivos).
- **Como obter:** ver [`data/README.md`](data/README.md). Os dados brutos **não são versionados**.

## 3. Arquitetura

```
SINASC (CSV) → tratamento e governança → treino (scikit-learn Pipeline)
            → serviço Python (FastAPI) ←→ API Spring Boot ←→ Front-end web (Streamlit)
                                              └── banco relacional
```

| Pasta | Conteúdo |
|-------|----------|
| [`ml/`](ml/) | Tratamento dos dados, treino, avaliação e serviço do modelo (Python) |
| [`backend/`](backend/) | API REST em Java + Spring Boot, em camadas (controller, service, repository) |
| [`frontend/`](frontend/) | Aplicação web em Streamlit (Python), que consome a API |
| [`governanca/`](governanca/) | Script de governança (catálogo, qualidade, k-anonimato e contrato da API) e suas saídas agregadas |
| [`docs/`](docs/) | Model card e documento de governança de dados |
| [`data/`](data/) | Instruções para obter os dados (conteúdo bruto fora do Git) |

## 4. Resultados do modelo

**Modelo:** Random Forest balanceado (`class_weight="balanced"`, 100 árvores, profundidade máxima 12), dentro de um Pipeline do scikit-learn com o pré-processamento. Versão 1.0.0. Foi treinado com 96.624 registros e avaliado uma única vez nos 24.156 registros de teste, separados antes de qualquer ajuste.

**Métrica principal:** recall da classe "baixo peso", porque o erro mais custoso é o falso negativo (seção 1). O limiar de decisão foi fixado em **0,43** na validação cruzada, sem olhar o conjunto de teste.

**Resultado no conjunto de teste (limiar 0,43):**

- **Recall:** 0,7398. O modelo encontra cerca de 74% dos bebês com baixo peso.
- **Precision:** 0,1263. Só cerca de 1 em cada 8 alertas é um caso real.
- **F2-score:** 0,3753. **Average Precision:** 0,2719. **ROC-AUC:** 0,6407.
- **Matriz de confusão:** 1.845 acertos e 649 casos perdidos entre os bebês com baixo peso; 8.901 acertos e 12.761 falsos alarmes entre os demais.

**Comparação com o baseline:** o `DummyClassifier` (sempre "sem baixo peso") tem recall 0, Average Precision 0,1032 (igual à prevalência de 10,32%) e ROC-AUC 0,5. O modelo é melhor que o acaso, mas a capacidade de separar os casos é **limitada**.

**Faixas de risco:** o score (de 0 a 1, **não é probabilidade** nem chance) é dividido em três faixas, com limites calculados por percentis nas predições de validação cruzada do treino. No conjunto de teste:

- **BAIXO:** 49,7% das gestantes; 7,2% delas tiveram bebê com baixo peso.
- **MÉDIO:** 34,3% das gestantes; 9,5% com baixo peso.
- **ALTO:** 15,9% das gestantes; 21,9% com baixo peso (o dobro da média). Essa faixa reúne 33,8% de todos os casos.

As faixas servem para ordenar a prioridade de acompanhamento e não equivalem ao limiar de 0,43. Detalhes no [model card](docs/model-card.md) e em [`ml/modelagem.md`](ml/modelagem.md).

## 5. Limitações

- **Desempenho limitado:** ROC-AUC de 0,64 e muitos falsos positivos. Apoia a priorização, mas **não serve para diagnóstico nem triagem clínica**.
- **Score não calibrado:** ordena as gestantes, mas não é a chance de baixo peso. O front mostra só a pontuação e a faixa.
- **Atributos limitados:** só os dez dados disponíveis no pré-natal. Peso e altura da mãe, tabagismo e hipertensão não estão na base, e dados do parto foram removidos para evitar vazamento.
- **Vieses:** raça/cor foi excluída, o que não garante ausência de vieses. O desempenho por subgrupo não foi avaliado.
- **Base restrita:** município de São Paulo, 2024 (cerca de dois anos antes do trabalho), sem validação externa nem clínica.
- **Faixas e dados ausentes:** os limites das faixas vêm de percentis do treino e podem mudar com dados novos. A sensibilidade a campos ausentes foi testada em um único registro fictício.
- **Qualidade do registro:** dados retrospectivos com inconsistências (seção 5 de [`docs/governanca.md`](docs/governanca.md)).

## 6. Conformidade com a LGPD

Resumo do [documento de governança](docs/governanca.md), que traz o catálogo, as regras de qualidade, os papéis (*Data Owner*, *Steward* e *Custodian*) e a matriz de papéis × recursos. As tabelas de apoio são geradas pelo script em [`governanca/`](governanca/).

- **Classificação:** a base não traz nome, CPF nem endereço, mas raça/cor e todos os atributos de saúde são **dados pessoais sensíveis** (art. 5º, II). Cada coluna tem classificação e decisão de uso no catálogo.
- **Finalidade e necessidade:** o modelo usa só os 10 atributos do pré-natal. Ficaram de fora quase-identificadores sem necessidade (data de nascimento, município, ocupação), raça/cor (risco de discriminação) e dados do parto (vazamento). O formulário não pede nada que identifique a gestante.
- **Proteção:** dados brutos e de treino **não são versionados**. A tabela agregada publicável omite células com menos de 5 registros (**k ≥ 5**).
- **Acesso:** dois perfis verificados no back-end. O **operador** faz predições e pede revisão das próprias; o **gestor/auditor** vê o histórico e a auditoria, responde as revisões e cadastra usuários. Não há cadastro público.
- **Segurança:** senhas com BCrypt, JWT com expiração de 2 horas, segredos em variáveis de ambiente, HTTPS no sistema publicado e auditoria de login, falhas de login, usuários, registros, predições e revisões.
- **Revisão humana (art. 20):** o operador pede pelo botão **Solicitar revisão humana**, com motivo; o gestor responde na Auditoria com um parecer. Ficam registrados quem pediu, quem respondeu e as datas.
- **Prazos:** histórico guardado por 5 anos e resposta à revisão em até 5 dias úteis, definidos pelo grupo no papel de controlador e justificados na seção 9 da governança.
- **Pendências:** criptografia em repouso, refresh token e limite de tentativas de login estão propostos, não implementados.

## 7. Como executar

O sistema já está publicado (links no início). Para rodar localmente com Docker:

1. Copie `.env.example` para `.env` e preencha o `JWT_SECRET` (32 caracteres ou mais) e o gestor inicial (`ADMIN_EMAIL` e `ADMIN_PASSWORD`).
2. Rode `docker compose up --build`.
3. Acesse o front em http://localhost:8501 e o Swagger em http://localhost:8080/swagger-ui.html. Entre com o gestor do `.env`, que cadastra os operadores.

O compose sobe o PostgreSQL, o serviço do modelo, a API e o front. O Flyway cria as tabelas na primeira execução.

- **Publicação:** o [`render.yaml`](render.yaml) cria tudo no Render (**New > Blueprint**), pedindo `MODEL_SERVICE_URL`, `API_URL`, `ADMIN_EMAIL` e `ADMIN_PASSWORD`.
- **Cada parte separada:** [`backend/`](backend/README.md) (Java 21), [`frontend/`](frontend/README.md) (Python 3.12+), [`ml/`](ml/README.md) (Python 3.11, treino com o `DNRE2024.csv`) e [`governanca/`](governanca/README.md).

## 8. Equipe

| Integrante | Frente |
|------------|--------|
| Marcus Mikael | Inteligência Artificial — dados e modelagem |
| JP Lima | Inteligência Artificial — avaliação e explicabilidade |
| Marcos André | Governança de Dados |
| Rodolfo Dheymison | Back-end |
| Carlos Arthur | Back-end |
| Antonio | Gestão, front-end, deploy e organização do repositório |

## 9. Declaração de uso de IA generativa

Conforme a Resolução nº 005/2026 (CONSUP) da UNIFSA, declaramos as ferramentas de IA generativa utilizadas e as tarefas em que foram usadas:

| Ferramenta | Tarefa | Quem usou |
|------------|--------|-----------|
| Claude Code (Anthropic) | Geração do código do front-end (Streamlit), dos testes, dos Dockerfiles, do docker-compose, além de apoio na revisão dos PRs. Tudo foi revisado e testado pelo integrante | Antonio |
| ChatGPT (OpenAI) | Apoio na geração de código do pipeline de IA (preparação dos dados, treino e avaliação do modelo), com revisão do integrante | Marcus Mikael |
| Claude (Anthropic) e ChatGPT (OpenAI) | Apoio na implementação do serviço de predição (FastAPI), na identificação de erros, na elaboração da documentação e para tirar dúvidas, com revisão do integrante | JP Lima |
| Claude (Anthropic) | Back-end: segurança e usuários (JWT, BCrypt, perfis, CRUD de usuários e auditoria de acessos); ajustes da revisão (segredos de exemplo, cadastro público fechado e auditoria de falhas de login); testes de integração (login, auditoria e senha no PUT) e instruções para Windows no README do back-end; cliente do serviço de IA (`ModeloClient`: conversão dos campos, tratamento dos erros 503 e 422, testes e `DadosPredicao.de(RegistroAnalise)`). Tudo foi revisado, executado e testado pelo integrante (`mvn test` e Swagger) | Rodolfo Dheymison |
| Claude (Anthropic) | Geração e revisão do script de governança (`governanca/governanca_sinasc.py`) e dos textos do documento de governança, com revisão do integrante | Marcos André |
| Claude Code (Anthropic) e ChatGPT (OpenAI) | Claude Code: apoio na escrita do código do back-end (entidades, CRUD de registros, predições e revisão humana). ChatGPT: explicação de conceitos e do código. Tudo foi revisado e testado pelo integrante | Carlos Arthur |

O grupo é capaz de explicar e defender todo o conteúdo entregue.

## 10. Referências e fontes

- **Dados:** SINASC — Sistema de Informações sobre Nascidos Vivos. Prefeitura de São Paulo, Secretaria Municipal da Saúde. Arquivo `DNRE2024.csv` e dicionário de dados. Disponível em: <https://prefeitura.sp.gov.br/web/saude/w/epidemiologia_e_informacao/nascidos_vivos/306422>. Acesso em: novembro de 2026.
- **Legislação:** Lei nº 13.709/2018 (Lei Geral de Proteção de Dados Pessoais — LGPD).
- **Modelo e dados (Python):** pandas, NumPy, SciPy, scikit-learn, joblib, SHAP, matplotlib, Jupyter, FastAPI, Uvicorn e Pydantic (versões em [`ml/requirements.txt`](ml/requirements.txt)).
- **Back-end (Java):** Spring Boot 3.3 (Web, Security, Data JPA e Validation), Flyway, PostgreSQL, H2 (testes), JJWT e springdoc-openapi (versões em [`backend/pom.xml`](backend/pom.xml)).
- **Front-end:** Streamlit, Requests e pandas (versões em [`frontend/requirements.txt`](frontend/requirements.txt)).
