# Dados

Os **dados brutos não são versionados** (exigência do trabalho). Esta pasta guarda só as instruções para obtê-los.

## Fonte

SINASC — Dados abertos da Prefeitura de São Paulo (Secretaria Municipal da Saúde), em <https://prefeitura.sp.gov.br/web/saude/w/epidemiologia_e_informacao/nascidos_vivos/306422>. Existe um arquivo por ano (2015–2025), em CSV, XLSX ou DBF.

## Como obter

1. Baixar o **CSV de um ano fechado** (o ano corrente é preliminar) e o **dicionário de dados do SINASC**, ambos na mesma página.
2. Salvar o CSV em `data/raw/` (pasta ignorada pelo Git).
3. Ao abrir o CSV no Excel, importar como UTF-8 para não quebrar os acentos.

Quem lê os dados: os notebooks e as funções de [`ml/src/`](../ml/src/) (treino) e o script de [`governanca/`](../governanca/) (qualidade e catálogo).

## Ano utilizado

2024, por ser um ano fechado e com dados consolidados. O arquivo é o `DNRE2024.csv` (120.786 registros, 37 colunas), que deve ficar em `data/raw/DNRE2024.csv`, caminho lido por [`ml/src/data_preparation.py`](../ml/src/data_preparation.py).
