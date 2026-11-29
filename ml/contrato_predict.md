
# Contrato do serviço de predição — `POST /predict`


**Status: v0.3 (modelo `1.0.0`).** Fonte da verdade no código: [`service/schemas.py`](service/schemas.py). O back-end (Spring Boot) segue este contrato. O front-end (Streamlit) fala só com o back-end, que converte os campos para camelCase.

## Endpoints

| Método | Rota | Descrição |
|---|---|---|
| POST | `/predict` | Recebe os dados do pré-natal e devolve o score, a faixa de risco e os fatores |
| GET | `/health` | Verifica se o serviço está de pé: `{"status": "ok"}` |
| GET | `/model/version` | Versão do modelo em uso: `{"versao_modelo": "1.0.0"}` |

## Entrada

Os **10 campos devem estar presentes** no JSON. Os que aceitam `null` estão marcados na tabela.

```json
{
  "FxEtPartur": "25-29",
  "ESTCIVMAE": 2,
  "ESCMAE2010": 5,
  "GRAVIDEZ": 1,
  "QTDGESTANT": 1,
  "QTDPARTNOR": 0,
  "QTDPARTCES": 0,
  "QTDFILVIVO": 1,
  "QTDFILMORT": 0,
  "MESPRENAT": 2
}
```

| Campo | Aceita `null` | Valores válidos | Observação |
|---|---|---|---|
| `FxEtPartur` | sim | `10-14`, `15-19`, `20-24`, `25-29`, `30-34`, `35-39`, `40-44`, `45-49`, `>=50` ou `null` | Texto exato, com **hífen** (`-`), nunca travessão (`–`). `null` = ignorado |
| `ESTCIVMAE` | sim | 1 a 5, 9 ou `null` | `null` ou `9` = ignorado |
| `ESCMAE2010` | sim | 0 a 5, 9 ou `null` | `null` ou `9` = ignorado |
| `GRAVIDEZ` | sim | 1 a 3, 9 ou `null` | `null` ou `9` = ignorado |
| `QTDGESTANT` | não | inteiro de 0 a 15 | Gestações anteriores |
| `QTDPARTNOR` | não | inteiro de 0 a 15 | Partos vaginais anteriores |
| `QTDPARTCES` | não | inteiro de 0 a 15 | Partos cesáreos anteriores |
| `QTDFILVIVO` | não | inteiro de 0 a 15 | Filhos vivos |
| `QTDFILMORT` | não | inteiro de 0 a 15 | Perdas fetais |
| `MESPRENAT` | sim | 1 a 9 ou `null` | `null` = pré-natal **não iniciado ou não informado** (os dois casos são tratados do mesmo jeito, pelo `MESPRENAT_AUSENTE`). O `9` é o nono mês, e não "ignorado" |

Regras (todas devolvem **HTTP 422** quando violadas):

- Nas colunas `ESTCIVMAE`, `ESCMAE2010` e `GRAVIDEZ`, `null` e `9` viram "Ignorado" dentro do serviço (o resultado é o mesmo).
- O texto `Ign` **não** é aceito como valor: o cliente envia `null`.
- Valores fora da lista são rejeitados, e não corrigidos em silêncio (por exemplo `MESPRENAT` 10 ou 99, mesmo que o pipeline aceitasse o 99).
- Tipos exatos: `"1"` (texto) e `true` não valem no lugar de `1`.
- Consistência: `QTDPARTNOR + QTDPARTCES` não pode ser maior que `QTDGESTANT`.
- Campos extras (por exemplo `PESO`) são rejeitados: o serviço só aceita os 10 atributos.
- O indicador `MESPRENAT_AUSENTE` é criado dentro do pipeline; **não** faz parte da entrada.
- O máximo 15 das colunas `QTD*` é regra da API e **não** foi aplicado aos dados de treino. A confirmar com o Marcos André nas regras de qualidade.

## Saída (HTTP 200)

```json
{
  "score": 0.724044,
  "faixa_risco": "ALTO",
  "fatores": [
    {
      "atributo": "GRAVIDEZ",
      "valor": null,
      "impacto": 0.2337,
      "direcao": "AUMENTA"
    },
    {
      "atributo": "MESPRENAT",
      "valor": null,
      "impacto": 0.0927,
      "direcao": "AUMENTA"
    },
    {
      "atributo": "ESTCIVMAE",
      "valor": 2,
      "impacto": 0.036,
      "direcao": "REDUZ"
    }
  ],
  "versao_modelo": "1.0.0"
}
```

| Campo | Tipo | Descrição |
|---|---|---|
| `score` | número de 0 a 1 | Score experimental do modelo (Random Forest balanceado). **Não é probabilidade calibrada**: não exibir como "chance de X%" |
| `faixa_risco` | `BAIXO`, `MEDIO` ou `ALTO` | Sem acento, para virar enum no Java. Calculada a partir do `score` (tabela abaixo) |
| `fatores` | lista | Os **3 principais** fatores da explicação (SHAP), do maior impacto para o menor |
| `fatores[].atributo` | texto | Coluna **original** do SINASC (soma das colunas do one-hot; nunca `FxEtPartur_25-29`). `MESPRENAT_AUSENTE` entra em `MESPRENAT` |
| `fatores[].valor` | texto, número ou `null` | Valor do atributo no caso analisado (`9` já vem como `null`) |
| `fatores[].impacto` | número | Magnitude absoluta da contribuição do atributo, expressa em pontos de score. A direção é informada separadamente em `fatores[].direcao`. Não é percentual nem probabilidade |
| `fatores[].direcao` | `AUMENTA` ou `REDUZ` | Efeito sobre o score |
| `versao_modelo` | texto | Versão do modelo usado (o back-end grava no histórico) |

O serviço **não** devolve a classe prevista nem o limiar de decisão: o back-end deve usar só `faixa_risco`.

O back-end transforma `direcao` e `atributo` no texto em linguagem do usuário que o front mostra.

Os fatores do SHAP mostram a contribuição de cada atributo para a previsão do modelo e **não indicam relação de causa e efeito**.

## Faixas de risco

Lidas do `ml/artifacts/metadata.json` (modelo `1.0.0`). São **percentis 50 e 85 das predições out-of-fold do treino**, ou seja, posições relativas na distribuição de referência, e não probabilidades de baixo peso.

| Faixa | Score |
|---|---|
| `BAIXO` | menor que 0,4495018644184755 |
| `MEDIO` | de 0,4495018644184755 até menos de 0,5042154221007533 |
| `ALTO` | 0,5042154221007533 ou mais |

Os limites acima são os valores exatos dos metadados. O serviço classifica a faixa com o score antes do arredondamento para seis casas decimais na resposta. O limiar binário de 0,43 é usado na avaliação do classificador, não para definir as faixas nem como campo da resposta.

## Erros

Entrada inválida devolve **HTTP 422** no formato padrão do FastAPI:

```json
{
  "detail": [
    {
      "type": "extra_forbidden",
      "loc": ["body", "PESO"],
      "msg": "Extra inputs are not permitted"
    }
  ]
}
```

O back-end deve traduzir esse erro para o seu formato padronizado de erros.

## Versão provisória (mock)

Com a variável `MODELO_MOCK=1`, o serviço devolve respostas **inventadas**, só para integrar. A versão `0.0.0-mock` identifica isso. Os scores são coerentes com as faixas reais acima.

| Ordem | Entrada | Resposta do mock |
|---|---|---|
| 1 | `MESPRENAT` é `null` | `ALTO` (score 0,62) |
| 2 | `GRAVIDEZ` 2 ou 3 | `MEDIO` (score 0,47) |
| 3 | qualquer outra | `BAIXO` (score 0,30) |

As regras são avaliadas na ordem da tabela e **vale a primeira que se aplicar**. Exemplo: `MESPRENAT` nulo e `GRAVIDEZ` 2 ao mesmo tempo resultam em `ALTO`.

Isso **não** representa o modelo e não pode ir para o deploy final.

## Como rodar

```bash
cd ml
pip install -r service/requirements.txt -r service/requirements-dev.txt
cd service
MODELO_MOCK=1 uvicorn main:app --reload --port 8000   # mock
uvicorn main:app --reload --port 8000                  # modelo real
pytest                                                 # testes do contrato
```

Docs interativas em http://localhost:8000/docs.

Com Docker (a partir da pasta `ml/`, porque a imagem inclui `src/` e `artifacts/`):

```bash
cd ml
docker build -f service/Dockerfile -t sinasc-ml .
docker run -p 8000:8000 sinasc-ml
```

Para subir o mock no container:

```bash
docker run -e MODELO_MOCK=1 -p 8000:8000 sinasc-ml
```
