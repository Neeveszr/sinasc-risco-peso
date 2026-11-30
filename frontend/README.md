# frontend — Aplicação web (Streamlit)

Responsável: Antonio.

O front conversa **só com a API Spring Boot**: nunca chama o serviço do modelo nem o banco diretamente. O controle de acesso é feito pelo back-end; o front só esconde as telas que o perfil não usa.

## Telas

| Tela | Arquivo | Perfil | Conteúdo |
|------|---------|--------|----------|
| Login | `paginas/login.py` | público | E-mail e senha (`POST /api/auth/login`) |
| Nova predição | `paginas/predicao.py` | operador | Formulário dos 10 atributos, com validação |
| Resultado | `paginas/resultado.py` | operador | Faixa de risco em linguagem do usuário, o que a faixa significou nos dados de treino, pontuação do modelo (não é chance), principais fatores, aviso de apoio à decisão e botão **Solicitar revisão humana** |
| Auditoria | `paginas/auditoria.py` | gestor/auditor | Duas abas: histórico com filtros por período, usuário e faixa de risco; e fila de pedidos de revisão, onde o gestor registra o parecer |
| Sobre o modelo | `paginas/transparencia.py` | todos | Model card para o usuário: dados, como ler a pontuação e as faixas, desempenho e limitações do modelo 1.0.0 |
| Privacidade | `paginas/privacidade.py` | todos | Dados coletados, finalidade, retenção e quem acessa (texto da seção 10 de `docs/governanca.md`) |

Outros arquivos: `app.py` (entrada e menu por perfil), `api.py` (cliente da API), `campos.py` (os 10 atributos, rótulos e validação), `sessao.py` (token e usuário logado), `mock.py` (respostas do modo demonstração).

## Como executar

Pré-requisito: Python 3.12 ou mais recente. Na pasta `frontend/`, no PowerShell:

```powershell
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install -r requirements-dev.txt
```

Com a API rodando em `http://localhost:8080`:

```powershell
streamlit run app.py
```

Sem a API (modo demonstração, com resultados fictícios e um aviso no topo da tela):

```powershell
$env:API_MOCK = "1"; streamlit run app.py
```

No modo demonstração qualquer senha entra; e-mail começando com `gestor` entra como gestor/auditor.

Testes (rodam em modo demonstração, sem API):

```powershell
python -m pytest
```

### Variáveis de ambiente

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `API_URL` | `http://localhost:8080` | Endereço da API Spring Boot |
| `API_TIMEOUT` | `15` | Espera máxima por resposta, em segundos |
| `API_MOCK` | `0` | `1` liga o modo demonstração (não chama a API) |
| `PORT` | `8501` | Porta do Streamlit no container |

### Docker

```powershell
docker build -t sinasc-frontend .
docker run -p 8501:8501 -e API_URL=http://host.docker.internal:8080 sinasc-frontend
```

A hospedagem precisa aceitar **WebSocket** (o Streamlit depende disso).

## Rotas do back-end usadas pelo front

Todas as chamadas ficam em `api.py`. Os campos vão em camelCase; o back-end converte para as colunas do SINASC antes de chamar o serviço do modelo. Campo categórico não informado vai como `null`. `mesInicioPrenatal: null` significa **pré-natal não iniciado ou não informado**. Faixa etária usa hífen (`25-29`).

- `POST /api/auth/login`: login, devolve o token JWT e o usuário.
- `GET /api/usuarios`: lista de usuários (só gestor/auditor), usada no filtro e para mostrar o nome na Auditoria.
- `POST /api/registros` e depois `POST /api/registros/{id}/predicoes`: a predição é feita em duas chamadas. A primeira salva os 10 atributos (validação do `RegistroRequest`, erro 422 com a lista de campos); a segunda chama o modelo e grava a predição (erro 503 se o modelo estiver fora do ar).
- `GET /api/predicoes` (só gestor/auditor): histórico paginado. Filtros `inicio` e `fim` (instantes em UTC; o front converte os dias escolhidos no horário de Brasília), `usuarioId`, `faixaRisco` (`BAIXO`, `MEDIO`, `ALTO`), `page`, `size` e `sort=criadoEm,desc`.
- `POST /api/predicoes/{id}/revisao` (só operador, na própria predição): pedido de revisão humana, com corpo `{"motivo": "texto"}`. O motivo é obrigatório, até 500 caracteres (422 se vier vazio) e só pode haver um pedido pendente por predição (409). A predição volta com `revisaoSolicitada: true` no histórico enquanto o pedido estiver pendente.
- `GET /api/revisoes?status=PENDENTE` (só gestor/auditor): fila de pedidos de revisão, com motivo, faixa e pontuação da predição. `status=CONCLUIDA` traz os já respondidos.
- `PUT /api/revisoes/{id}/conclusao` (só gestor/auditor): resposta ao pedido, com corpo `{"parecer": "texto"}`. O parecer é obrigatório (422) e o pedido só pode ser respondido uma vez (409).

Corpo do registro:

```json
{
  "faixaEtaria": "25-29",
  "estadoCivil": 5,
  "escolaridade": 3,
  "tipoGravidez": 1,
  "gestacoesAnteriores": 1,
  "partosNormais": 1,
  "partosCesareos": 0,
  "filhosVivos": 1,
  "perdasFetais": 0,
  "mesInicioPrenatal": 2
}
```

| Campo da API | Coluna SINASC | Valores |
|--------------|---------------|---------|
| `faixaEtaria` | `FxEtPartur` | `10-14` … `45-49`, `>=50` ou `null` |
| `estadoCivil` | `ESTCIVMAE` | 1 a 5 ou `null` |
| `escolaridade` | `ESCMAE2010` | 0 a 5 ou `null` |
| `tipoGravidez` | `GRAVIDEZ` | 1 a 3 ou `null` (o front sempre envia 1 a 3: o campo é obrigatório na tela) |
| `gestacoesAnteriores` | `QTDGESTANT` | 0 a 15 |
| `partosNormais` | `QTDPARTNOR` | 0 a 15 |
| `partosCesareos` | `QTDPARTCES` | 0 a 15 |
| `filhosVivos` | `QTDFILVIVO` | 0 a 15 |
| `perdasFetais` | `QTDFILMORT` | 0 a 15 |
| `mesInicioPrenatal` | `MESPRENAT` | 1 a 9 ou `null` (não iniciado ou não informado) |

Regra de consistência validada no front e no back-end: `partosNormais + partosCesareos <= gestacoesAnteriores`.

O tipo de gravidez é obrigatório no front porque o modelo trata "não informado" como sinal de risco alto (`ml/modelagem.md`): deixar o campo em branco por descuido mudaria o resultado.

Resposta da predição (`201`):

```json
{
  "id": 15,
  "registroAnaliseId": 15,
  "usuarioId": 2,
  "score": 0.887262,
  "faixaRisco": "ALTO",
  "fatores": [
    {"campo": "tipoGravidez", "rotulo": "Tipo de gravidez", "valor": 2, "impacto": 0.3438, "direcao": "AUMENTA"}
  ],
  "versaoModelo": "1.0.0",
  "criadoEm": "2026-11-29T14:03:00Z"
}
```

`score` vai de 0 a 1 e **não é probabilidade** (o modelo não é calibrado): o front mostra a faixa e a pontuação, nunca um percentual de chance. `faixaRisco` vem pronta do serviço do modelo, com os limites do `ml/artifacts/metadata.json`. Cada fator vira um texto como "Tipo de gravidez: Dupla (gêmeos)" (`campos.descrever_fator`), com a seta de `direcao`. O `impacto` só serve para ordenar os fatores e não é exibido.

`revisaoSolicitada` indica se há pedido de revisão pendente para a predição.

## Uso de IA generativa

O código do front foi gerado com apoio de IA. Registrar a ferramenta e a tarefa na seção 9 do [README](../README.md).
