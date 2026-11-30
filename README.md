# sinasc-risco-peso

Sistema de apoio à decisão para UBS: alerta o risco de **baixo peso ao nascer** com base nos dados do SINASC (município de São Paulo), com IA explicável, governança de dados conforme a LGPD e API em Spring Boot.

> Trabalho Final Integrado — Inteligência Artificial · Governança de Dados · Desenvolvimento Back-end (UNIFSA, Engenharia de Software).
> **Contexto 4, Variante A.**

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
| [`backend/`](backend/) | API REST em Java + Spring Boot |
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

- **Desempenho limitado:** ROC-AUC de 0,64 e muitos falsos positivos. O sistema apoia a priorização, mas **não serve para diagnóstico nem triagem clínica**.
- **Score não calibrado:** a pontuação ordena as gestantes, mas não é a chance de o bebê nascer com baixo peso. O front mostra só a pontuação e a faixa.
- **Atributos limitados:** só entram os dez dados disponíveis no pré-natal. Fatores importantes, como peso e altura da mãe, tabagismo e hipertensão, não estão na base. O total de consultas e a duração da gestação só são conhecidos no parto e foram removidos para evitar vazamento.
- **Vieses:** raça/cor da mãe foi excluída por minimização de dados sensíveis, mas isso não garante que o modelo esteja livre de vieses. O desempenho por subgrupo não foi avaliado.
- **Base restrita:** município de São Paulo, ano de 2024 (cerca de dois anos antes da data do trabalho). O modelo não tem validação externa nem clínica e pode não funcionar em outra população ou período.
- **Faixas experimentais:** os limites vêm de percentis do treino e a proporção de gestantes em cada faixa pode mudar com dados novos.
- **Dados ausentes:** pouca informação de treino com tipo de gravidez ignorado. A sensibilidade a campos ausentes foi testada em um único registro fictício.
- **Qualidade do registro:** os dados são retrospectivos e têm inconsistências (seção 5 de [`docs/governanca.md`](docs/governanca.md)).

## 6. Conformidade com a LGPD

Resumo do [documento de governança](docs/governanca.md). As tabelas de apoio são geradas por [`governanca/governanca_sinasc.py`](governanca/governanca_sinasc.py) e ficam em [`governanca/saida/`](governanca/saida/).

**Classificação dos dados.** A base não traz nome, CPF nem endereço, mas tem dados pessoais. Raça/cor e todos os atributos de saúde (antecedentes obstétricos, pré-natal, parto e dados do recém-nascido) são **dados pessoais sensíveis** (LGPD, art. 5º, II). Idade, escolaridade, estado civil e ocupação são dados pessoais. Cada coluna tem classificação LGPD, nível de confidencialidade e decisão de uso no catálogo (`01_catalogo_dados.csv`).

**Finalidade e necessidade.** O sistema só usa os dados para apoiar a priorização do pré-natal. O modelo usa apenas os 10 atributos disponíveis nessa fase, e cada um tem justificativa no catálogo. Ficaram de fora:

- **Quase-identificadores sem necessidade:** data de nascimento, município, UF de naturalidade, ocupação e faixa etária do pai.
- **Raça/cor da mãe:** dado sensível, sem necessidade demonstrada e com risco de discriminação.
- **Dados do parto e posteriores ao pré-natal:** semanas de gestação, Apgar, tipo de parto, consultas e outros, que também causariam vazamento no modelo.

O formulário do sistema não pede nenhum dado que identifique a gestante.

**Proteção dos dados.**

- Os dados brutos, intermediários e de treino **não são versionados** (`data/` está no `.gitignore`); no repositório só entram contagens e tabelas agregadas.
- A tabela agregada publicável (`09_tabela_publicavel_k5.csv`) omite células com menos de 5 registros (**k ≥ 5**).
- Na base de treino, 13,2% dos registros estão em combinações com menos de 5 pessoas. Esse risco é aceito porque a base não é publicada, e é tratado com controle de acesso.
- Pseudonimização não se aplica, porque a base não tem identificador direto.

**Qualidade dos dados.** Regras de completude, acurácia, consistência e tempestividade, com contagens antes e depois (`02_qualidade_antes_depois.csv`). Nada é excluído por suspeita: só saem 5 duplicatas exatas e 1 registro sem peso (120.786 → 120.780). Valores fora de faixa e inconsistências entre contagens obstétricas são sinalizados para revisão.

**Papéis.** No trabalho, o grupo simula os papéis de um uso real: a Secretaria Municipal da Saúde como controladora e *Data Owner*, a vigilância em saúde como *Data Steward*, a TI ou o provedor de nuvem como *Data Custodian*, a equipe de desenvolvimento e a hospedagem como operadoras, e um encarregado indicado pelo controlador.

**Controle de acesso na aplicação.** Há dois perfis, verificados no back-end (não só na tela):

- **OPERADOR:** faz predições e pode pedir revisão humana das próprias predições.
- **GESTOR_AUDITOR:** vê o histórico geral com filtros e a auditoria, responde os pedidos de revisão e cadastra os usuários. Não existe cadastro público: o primeiro gestor vem das variáveis `ADMIN_EMAIL` e `ADMIN_PASSWORD`.

A matriz completa de papéis × recursos está na seção 7 do documento de governança.

**Segurança.**

- **Senhas:** guardadas só como hash BCrypt.
- **Autenticação:** token JWT com expiração de 2 horas.
- **Segredos:** `JWT_SECRET` e a senha do gestor ficam fora do repositório, nas variáveis de ambiente.
- **Criptografia em trânsito:** HTTPS no sistema publicado.
- **Auditoria:** registra quem fez cada operação e quando: login, tentativas de login com falha (sem guardar a senha), criação e alteração de usuários, registros, predições, pedidos de revisão e respostas do gestor.

**Direitos do titular (LGPD, art. 20).** Todo resultado pode ter revisão humana pedida pelo botão **Solicitar revisão humana**. O pedido exige um motivo e aparece para o gestor na tela de Auditoria, onde ele registra o parecer. Ficam guardados quem pediu, quem respondeu, o motivo, o parecer e as datas.

**Prazos (propostas).** Retenção do histórico de predições por 5 anos e resposta à revisão em até 5 dias úteis. Os dois prazos estão na tela de Privacidade e dependem de aprovação do controlador.

**Pendências.**

- Criptografia em repouso, refresh token e limite de tentativas de login estão propostos, mas não implementados.
- As descrições do catálogo ainda precisam ser conferidas com o dicionário oficial do SINASC.

## 7. Como executar

### Com Docker (recomendado)

Pré-requisito: Docker com o Compose.

1. Copie o arquivo de exemplo e preencha os valores, principalmente o `JWT_SECRET` (32 caracteres ou mais) e o gestor inicial (`ADMIN_EMAIL` e `ADMIN_PASSWORD`):

   ```
   cp .env.example .env
   ```

2. Suba tudo:

   ```
   docker compose up --build
   ```

3. Acesse:
   - **Front-end:** http://localhost:8501
   - **API (Swagger):** http://localhost:8080/swagger-ui.html

O PostgreSQL sobe junto, e o Flyway cria as tabelas na primeira execução. Para entrar, use o gestor definido no `.env`. Os operadores são cadastrados por ele.

> O compose sobe quatro serviços: o banco, o serviço do modelo (`ml/service`, porta 8000, com documentação em http://localhost:8000/docs), a API e o front. A API só sobe depois que o banco e o modelo responderem. Para ver as telas sem a API, use `API_MOCK=1` no `.env`.

### Publicação (Render)

O sistema publicado roda no plano gratuito do [Render](https://render.com), configurado pelo [`render.yaml`](render.yaml): banco PostgreSQL, serviço do modelo, API e front, cada um com seu endereço público.

- **Front-end:** https://sinasc-front.onrender.com
- **API (Swagger):** https://sinasc-api.onrender.com/swagger-ui.html

> No plano gratuito cada serviço dorme após 15 minutos sem uso. O primeiro acesso depois disso leva cerca de 1 minuto (a primeira predição pode demorar um pouco mais, porque o modelo também acorda). O banco gratuito expira 30 dias após a criação.

Para publicar de novo: no Render, **New > Blueprint**, escolha este repositório e preencha as variáveis pedidas:

- `MODEL_SERVICE_URL`: endereço público do serviço do modelo (ex.: `https://sinasc-modelo.onrender.com`);
- `API_URL`: endereço público da API (ex.: `https://sinasc-api.onrender.com`);
- `ADMIN_EMAIL` e `ADMIN_PASSWORD`: gestor/auditor criado na primeira subida.

O `JWT_SECRET` é gerado pelo próprio Render. Os operadores são cadastrados pelo gestor em `POST /api/usuarios` (Swagger).

### Cada parte separada

- **Back-end:** [`backend/README.md`](backend/README.md) (Java 21, Maven e PostgreSQL pelo `backend/docker-compose.dev.yml`).
- **Front-end:** [`frontend/README.md`](frontend/README.md) (Python 3.13 e Streamlit).
- **Modelo:** [`ml/README.md`](ml/README.md) (o treino precisa do `DNRE2024.csv` em `data/raw/`, veja [`data/README.md`](data/README.md)).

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
| Claude Code (Anthropic) | Geração do código do front-end (Streamlit), dos testes, dos Dockerfiles, do docker-compose e da configuração do deploy no Render, além de apoio na revisão dos PRs. Tudo foi revisado e testado pelo integrante | Antonio |
| ChatGPT (OpenAI) | Apoio na geração de código do pipeline de IA (preparação dos dados, treino e avaliação do modelo), com revisão do integrante | Marcus Mikael |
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
