# governanca — Script de governança de dados

Responsável: Marcos André. O documento completo está em [`docs/governanca.md`](../docs/governanca.md).

O script [`governanca_sinasc.py`](governanca_sinasc.py) gera o catálogo de dados, as regras de qualidade (antes e depois), a completude, o k-anonimato, o contrato de entrada da API e a tabela agregada publicável.

## Como executar

Pré-requisitos: Python 3.11 com as dependências de [`ml/requirements.txt`](../ml/requirements.txt) e o arquivo `DNRE2024.csv` em `data/raw/` (veja [`data/README.md`](../data/README.md)).

Na raiz do projeto:

```
python governanca/governanca_sinasc.py
```

Para ler a base de outro lugar, defina `SINASC_RAW` com o caminho do CSV.

## Saídas

- `governanca/saida/` (versionada): só contagens e tabelas agregadas.
  - `01_catalogo_dados.csv`: descrição, tipo, faltantes, classificação LGPD, confidencialidade e decisão de cada coluna.
  - `02_qualidade_antes_depois.csv`: ocorrências de cada regra de qualidade.
  - `03_completude_variaveis.csv`: percentual de ausentes por variável do modelo.
  - `04_log_tratamento.json`: o que foi tratado e por quê.
  - `05_k_anonimato.json`: risco de reidentificação nas bases.
  - `06_contrato_entrada_api.json`: nomes e valores válidos dos 10 atributos na API e no serviço de IA.
  - `09_tabela_publicavel_k5.csv`: tabela agregada com células menores que 5 omitidas.
- `data/processed/` e `data/interim/` (não versionadas): base para análise de qualidade e listas por registro para revisão.
