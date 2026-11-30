# ml — Dados, modelo e serviço de predição

Responsáveis: Marcus Mikael (dados e modelagem), João Pedro Lima (avaliação, explicabilidade e serviço).

| Pasta | Conteúdo |
|-------|----------|
| `notebooks/` | Análise exploratória, tratamento e modelagem, executáveis do início ao fim |
| `src/` | Funções reutilizadas pelos notebooks: carga dos dados, variável alvo, separação de atributos, verificação de vazamento (`data_preparation.py`) e pipeline de pré-processamento (`preprocessing.py`) |
| `service/` | Serviço FastAPI que carrega o modelo e expõe `POST /predict`, `GET /health` e `GET /model/version` |
| `tests/` | Teste independente de inferência do modelo exportado |
| `artifacts/` | Modelo serializado (`.joblib`), metadados (versão, data, métricas, atributos, limiar) e esquema de entrada |

## Contrato do serviço

Consulte o [contrato da API de predição](contrato_predict.md).

## Como executar

Pré-requisito: Python 3.11. Na raiz do projeto:

```
python -m venv .venv
.venv\Scripts\activate          # Windows (no Linux/macOS: source .venv/bin/activate)
pip install -r ml/requirements.txt
```

### Treino e avaliação

1. Coloque o `DNRE2024.csv` em `data/raw/` (veja [`data/README.md`](../data/README.md)). O arquivo não é versionado.
2. Abra o Jupyter (`jupyter notebook`) e rode os notebooks em ordem, cada um do início ao fim:
   1. `01_analise_exploratoria.ipynb`: análise exploratória da base.
   2. `02_analise_preprocessamento.ipynb`: tratamento, remoção de vazamento e pipeline.
   3. `03_treinamento_modelos.ipynb`: baseline, modelos, validação cruzada, limiar e faixas. Gera `artifacts/modelo_sinasc.joblib`, `metadata.json` e `input_schema.json`.
   4. `04_avaliacao_faixas_teste.ipynb`: avaliação final no conjunto de teste.

Os notebooks encontram a raiz do repositório sozinhos, então podem ser abertos de qualquer pasta do projeto. Detalhes das decisões em [`modelagem.md`](modelagem.md) e no [model card](../docs/model-card.md).

### Teste de inferência

Confere o modelo exportado, os metadados e os limites das faixas com um registro fictício (não precisa da base):

```
python ml/tests/teste_inferencia.py
```

### Serviço de predição

```
cd ml/service
pip install -r requirements.txt
uvicorn main:app --port 8000
```

A documentação interativa fica em http://localhost:8000/docs. Os testes do serviço rodam com `pip install -r requirements-dev.txt` e `pytest`.
