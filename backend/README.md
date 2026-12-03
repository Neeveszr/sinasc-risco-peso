# Backend — API REST (Java + Spring Boot)

Responsáveis: Rodolfo Dheymison (segurança e usuários), Carlos Arthur (domínio e predição).

## Escopo básico (obrigatório)

- API REST em camadas (controladores, serviços, repositórios), com GET, POST, PUT e DELETE e códigos HTTP corretos.
- Banco relacional com ao menos 3 entidades relacionadas: usuários, registros analisados e histórico de predições.
- CRUD dos registros de análise, consultas individuais e listagens.
- Autenticação por e-mail e senha com JWT, senhas com BCrypt.
- Perfis `operador` e `gestor/auditor`, selecionados no back-end.
- Cada previsão gera um novo registro (registro, usuário, resultado, score, faixa, fatores, versão do modelo, data/hora), sem sobrescrever o histórico.
- Validação de entrada (inclusive as regras de qualidade da governança) e erros padronizados.
- Documentação Swagger/OpenAPI.

## Como executar

### Pré-requisitos

- Java 21 (JDK)
- Maven 3.9+ (`brew install maven` no macOS; no Windows, instale pelo site do Maven e confira com `mvn -v`)
- Docker (para o PostgreSQL 16) — ou um PostgreSQL local

> **Windows:** use o **PowerShell**. Onde o passo muda em relação ao macOS/Linux, há a versão em PowerShell logo abaixo.

### 1. Variáveis de ambiente

Copie `.env.example` para `.env` (não vai para o Git) e preencha. O `.env.example` traz `JWT_SECRET` e `ADMIN_PASSWORD` vazios de propósito: valores de exemplo são públicos e permitiriam forjar tokens ou entrar como gestor. No deploy, use valores gerados de verdade.

| Variável | Obrigatória | Descrição |
|---|---|---|
| `JWT_SECRET` | **sim** | Segredo do JWT. Gere com `openssl rand -hex 32` (macOS/Linux) ou o comando PowerShell abaixo (Windows). A API não sobe se estiver vazio, com menos de 32 caracteres ou com valor de exemplo |
| `DB_URL` | não | Padrão `jdbc:postgresql://localhost:5432/sinasc`. Sem ele, a URL é montada com `DB_HOST`, `DB_PORT` e `DB_NAME` (formato usado no Render) |
| `DB_USER` / `DB_PASSWORD` | não | Padrão `sinasc` / `sinasc` |
| `JWT_EXPIRATION_MINUTES` | não | Padrão `120` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | não | Cria o primeiro gestor/auditor (senha de 8 a 72 caracteres, de verdade: valores de exemplo são ignorados). **Sem isso ninguém cria contas** |
| `CORS_ORIGINS` | não | Origens liberadas para chamadas do navegador, separadas por vírgula. O front Streamlit chama a API pelo servidor e não depende disso |
| `MODEL_SERVICE_URL` | não | Padrão `http://localhost:8000` |
| `MODEL_SERVICE_TIMEOUT` | não | Espera pelo serviço do modelo, em segundos. Padrão `10` |

#### Gerar o `JWT_SECRET`

macOS/Linux:

```bash
openssl rand -hex 32
```

Windows (PowerShell), para **desenvolvimento local**, sem `openssl`:

```powershell
-join ((1..32) | ForEach-Object { '{0:x2}' -f (Get-Random -Maximum 256) })
```

O `Get-Random` **não é criptográfico**: serve só para testar no seu computador. Para o **deploy**, gere com um gerador criptográfico:

```powershell
# PowerShell 7
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))

# Windows PowerShell 5.1
$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); -join ($b | ForEach-Object { '{0:x2}' -f $_ })
```

Cole o resultado em `JWT_SECRET=` no `.env`, sem aspas e sem espaços.

### 2. Banco de dados

```bash
cd backend
docker compose -f docker-compose.dev.yml up -d
```

As tabelas são criadas sozinhas pelo Flyway (`src/main/resources/db/migration`) na primeira execução.

### 3. Subir a API

macOS/Linux:

```bash
cd backend
set -a; source .env; set +a      # carrega as variáveis do .env
mvn spring-boot:run
```

Windows (PowerShell):

```powershell
cd backend
Get-Content .env | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object { $k, $v = $_ -split '=', 2; Set-Item "env:$($k.Trim())" $v.Trim() }
mvn spring-boot:run
```

As variáveis carregadas valem só naquela janela do PowerShell: se abrir outra, rode o `Get-Content` de novo.

- API: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui.html
- Testes: `mvn test` (não precisa de Docker nem de PostgreSQL: os testes de integração usam um banco H2 em memória)

### Com Docker (tudo junto)

O `docker-compose.yml` da raiz já prevê o serviço `api` (`build: ./backend`). O `Dockerfile` está em `backend/Dockerfile`. Para o serviço `api` funcionar, passe também `ADMIN_EMAIL`, `ADMIN_PASSWORD` e `CORS_ORIGINS` no `environment`, além de `DB_URL`, `MODEL_SERVICE_URL` e `JWT_SECRET`.

## Autenticação e perfis

1. `POST /api/auth/login` com `{ "email", "senha" }` devolve um token.
2. Nas demais rotas, envie `Authorization: Bearer <token>`.
3. No Swagger, use o botão **Authorize** e cole o token.

Não existe cadastro público: **só um gestor/auditor cria contas** (`POST /api/usuarios`), escolhendo o perfil. O primeiro gestor vem do `ADMIN_EMAIL`/`ADMIN_PASSWORD`.

| Perfil | Como é criado |
|---|---|
| `OPERADOR` | Por um gestor/auditor (`POST /api/usuarios`) |
| `GESTOR_AUDITOR` | Por outro gestor ou pelo gestor inicial (`ADMIN_EMAIL`) |

O perfil é lido do banco a cada requisição: mudar o perfil ou desativar uma conta vale na hora, sem esperar o token expirar.

## Endpoints (segurança e usuários)

| Método e rota | Quem acessa | Resposta |
|---|---|---|
| `POST /api/auth/login` | público | 200 (token) / 401 |
| `GET /api/usuarios/eu` | qualquer perfil | 200 |
| `GET /api/usuarios` | gestor/auditor | 200 (paginado) |
| `GET /api/usuarios/{id}` | gestor/auditor | 200 / 404 |
| `POST /api/usuarios` | gestor/auditor | 201 / 409 / 422 |
| `PUT /api/usuarios/{id}` | gestor/auditor | 200 / 404 / 409 / 422 |
| `PUT /api/usuarios/{id}/perfil` | gestor/auditor | 200 / 404 / 409 |
| `DELETE /api/usuarios/{id}` | gestor/auditor | 204 (desativa a conta) |
| `GET /api/auditoria/acessos?usuarioId=&acao=` | gestor/auditor | 200 (paginado) |

Regras: ninguém desativa nem altera o perfil da própria conta; e-mail é único sem diferenciar maiúsculas; senha de 8 a 72 caracteres; campos desconhecidos no JSON geram 400.

No `PUT /api/usuarios/{id}`, para **não** trocar a senha, omita o campo `senha` (ou envie `null`). String vazia (`""`) ou só espaços retorna 422.

## Endpoints (registros, predições e revisões)

| Método e rota | Quem acessa | Resposta |
|---|---|---|
| `GET /api/registros` | qualquer perfil (operador vê só os seus) | 200 (paginado) |
| `GET /api/registros/{id}` | qualquer perfil (operador só os seus) | 200 / 404 |
| `POST /api/registros` | operador | 201 / 422 |
| `PUT /api/registros/{id}` | operador, dono do registro | 200 / 404 / 409 (já tem predição) / 422 |
| `DELETE /api/registros/{id}` | operador, dono do registro | 204 / 404 / 409 (já tem predição) |
| `POST /api/registros/{id}/predicoes` | operador, dono do registro | 201 / 404 / 422 / 503 (modelo fora do ar) |
| `GET /api/predicoes?usuarioId=&faixaRisco=&inicio=&fim=` | gestor/auditor | 200 (paginado) / 400 (início depois do fim) |
| `POST /api/predicoes/{id}/revisao` | operador, dono da predição | 201 / 403 / 404 / 409 (já há pedido pendente) / 422 (sem motivo) |
| `GET /api/revisoes?status=` | gestor/auditor | 200 (paginado) |
| `PUT /api/revisoes/{id}/conclusao` | gestor/auditor | 200 / 404 / 409 (já respondido) / 422 (sem parecer) |

`inicio` e `fim` são instantes ISO em UTC (ex.: `2026-11-01T03:00:00Z`). Registro de outro operador responde 404, para não revelar que ele existe. `status` aceita `PENDENTE` ou `CONCLUIDA`. Na resposta das predições, `revisaoSolicitada` indica se há pedido de revisão pendente; depois que o gestor responde, o operador pode pedir uma nova revisão.

## Registro de acessos

Ficam registrados: login bem-sucedido (`LOGIN`), **falhas de login** (`LOGIN_FALHA`), as ações de gestão de usuários e as operações de análise (`REGISTRO_CRIAR`, `REGISTRO_ATUALIZAR`, `REGISTRO_EXCLUIR`, `PREDICAO_CRIAR`, `REVISAO_SOLICITAR` e `REVISAO_CONCLUIR`). Nas falhas, o motivo real fica só na auditoria (`auth/email-desconhecido`, `auth/senha-incorreta` ou `auth/conta-inativa`); quem tenta logar recebe sempre a mesma resposta, 401. Se o e-mail não existe, o registro guarda o e-mail informado em `identificador`. A senha digitada nunca é gravada.

Para ver as tentativas que falharam: `GET /api/auditoria/acessos?acao=LOGIN_FALHA`.

## Erros padronizados

Formato RFC 7807 (`application/problem+json`): `title`, `status`, `detail`. Falhas de validação voltam com **422** e uma lista `erros` (`campo`, `mensagem`). Códigos usados: 400, 401, 403, 404, 409, 422, 500 e 503 (serviço do modelo indisponível).

## Organização do código

Arquitetura em camadas. Uma requisição passa por **controller → service → repository**, e cada camada fica num pacote:

```
br.edu.unifsa.sinasc
├── controller   recebe as requisições HTTP e devolve as respostas (Auth, Usuario, RegistroAnalise, Predicao, Revisao, Auditoria)
├── service      regras de negócio; o ModeloClient é o service que chama o serviço de IA
├── repository   acesso ao banco (Spring Data JPA)
├── model        entidades do banco (Usuario, RegistroAnalise, Predicao, RevisaoHumana, LogAcesso) e enums
├── dto          dados de entrada e saída da API e do serviço de IA
├── security     JWT, filtro de autenticação e permissões por perfil
├── exception    exceções e respostas de erro padronizadas
└── config       Swagger, criação do gestor inicial e valores de exemplo
```

O papel de cada camada:

- **Controller:** recebe a requisição, valida a entrada (`@Valid`), confere o perfil (`@PreAuthorize`) e chama um service. Não tem regra de negócio nem acessa o banco.
- **Service:** aplica as regras (quem pode acessar o quê, histórico imutável, revisão pendente única), grava a auditoria e devolve DTOs. O controller nunca recebe uma entidade.
- **Repository:** faz as consultas. As que têm filtros opcionais (histórico de predições e auditoria) usam `@Query` com JPQL.

Detalhes:

- **Usuário logado:** `@AuthenticationPrincipal AuthUser logado` no controller (`logado.id()`, `logado.perfil()`), repassado ao service.
- **Perfis nas rotas:** `@PreAuthorize(Permissoes.OPERADOR)` ou `@PreAuthorize(Permissoes.GESTOR_AUDITOR)`, definidos num ponto único (`security/Permissoes.java`).
- **Auditoria:** feita nos services, ao fim de cada operação: `auditoriaService.registrar(logado.id(), "PREDICAO_CRIAR", "predicao/" + id)`, sem dados pessoais no texto.
- **Erros:** os services lançam as exceções do pacote `exception`, tratadas em `exception/GlobalExceptionHandler.java`: `RequisicaoInvalidaException` (400), `AcessoNegadoException` (403), `RecursoNaoEncontradoException` (404), `ConflitoException` (409) e `RegraNegocioException` (422).
- **Banco:** migrations do Flyway em `src/main/resources/db/migration`: `V1` (usuário e auditoria), `V2` (falhas de login), `V3` (registros, predições e revisões) e `V4` (motivo da revisão).

## Decisões e pendências

- A matriz de papéis × recursos está definida em `docs/governanca.md` (seção 7). No código, as permissões ficam num ponto único (`security/Permissoes.java`).
- O cadastro público foi removido (PR #12), conforme a decisão registrada na governança: só o gestor/auditor cria contas. Para reabri-lo seria preciso recriar a rota e liberá-la no `SecurityConfig`.
- Ainda não há limite de tentativas de login (bloqueio ou atraso após várias falhas). As falhas só são registradas para auditoria.
- Exclusão de usuário é lógica (desativação), porque predições e auditoria referenciam o usuário.

## Uso de IA generativa

Declarado na seção 9 do [README](../README.md) da raiz.

## Serviço de IA (`ModeloClient`)

Cliente HTTP do serviço Python (FastAPI), `POST /predict`. Contrato em [`ml/contrato_predict.md`](../ml/contrato_predict.md) e [`governanca/saida/06_contrato_entrada_api.json`](../governanca/saida/06_contrato_entrada_api.json). Fica em `service/ModeloClient.java`.

```java
ResultadoModelo resultado = modeloClient.prever(dados);   // dados: DadosPredicao
```

- **Configuração:** `MODEL_SERVICE_URL` (padrão `http://localhost:8000`) e `MODEL_SERVICE_TIMEOUT` (segundos, padrão 10).
- **Entrada (`DadosPredicao`):** campos em camelCase, como o front envia. O cliente converte para os nomes do SINASC e envia os 10 atributos, com `null` onde não há valor. O `DadosPredicao` não valida: a validação da entrada é feita uma única vez, no `RegistroRequest` (pacote `dto`). Para montar os dados a partir de um registro salvo, use `DadosPredicao.de(registro)`.
- **Saída (`ResultadoModelo`):** `score` (de 0 a 1; não é uma probabilidade calibrada, não apresente como chance), `faixaRisco` (`BAIXO`, `MEDIO`, `ALTO`), `fatores` (os 3 principais) e `versaoModelo`. Cada fator traz `campo` (camelCase), `rotulo` (português), `valor`, `impacto` e `direcao` (`AUMENTA` ou `REDUZ`).
- **Não mostre o `impacto` como percentual:** ele está em pontos de score. Use só para ordenar os fatores e, junto com a `direcao`, indicar o efeito.

### Erros do serviço de IA

| Situação | Exceção | Resposta da API |
|---|---|---|
| Fora do ar, conexão recusada, timeout, erro 5xx ou resposta fora do contrato | `ModeloIndisponivelException` | **503** no formato padrão |
| O serviço rejeita os dados (422 dele) | `ModeloEntradaInvalidaException` | **422** no formato padrão, com `erros` (`campo` em camelCase e `mensagem`) |

Os testes não precisam do serviço real: usam `MockRestServiceServer`.
