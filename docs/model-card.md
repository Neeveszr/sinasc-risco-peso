# Model card — Risco de baixo peso ao nascer

| Campo | Conteúdo |
|-------|----------|
| **Versão do modelo** | `1.0.0` — Random Forest balanceado, artefato `ml/artifacts/modelo_sinasc.joblib`. |
| **Data de treino** | Treinamento definitivo registrado no notebook 03, anterior à exportação de 25/11/2026 às 22:46:30 UTC (19:46:30 UTC−3). O instante exato do treino não foi registrado separadamente; a data de exportação consta em [`metadata.json`](../ml/artifacts/metadata.json). |
| **Finalidade** | Estudar padrões associados ao baixo peso ao nascer (peso inferior a 2.500 g) e demonstrar, em ambiente acadêmico, uma possível organização de scores durante o pré-natal, após seu início e quando o tipo de gravidez estiver conhecido. Não indicado para decisões clínicas. |
| **Usuário** | Equipe de saúde da família da UBS e agentes comunitários de saúde, como público-alvo conceitual da demonstração acadêmica. Não se destina ao uso assistencial real. |
| **Dados utilizados** | SINASC, município de São Paulo, ano 2024 (120.780 registros após tratamento: 96.624 para treino e 24.156 para teste). Dez atributos mantidos, listados com justificativa em [`ml/selecao_atributos.md`](../ml/selecao_atributos.md). |
| **Colunas removidas (vazamento)** | 27 colunas excluídas da entrada por vazamento temporal, indisponibilidade, minimização, redundância ou por serem a origem do alvo. Justificativas em [`ml/selecao_atributos.md`](../ml/selecao_atributos.md). PESO foi utilizado somente para construir o alvo. |
| **Modelo e pré-processamento** | `RandomForestClassifier`, com 100 árvores, profundidade máxima 12, `class_weight="balanced"`, `min_samples_split=10`, `min_samples_leaf=5`, `max_features="sqrt"`, critério Gini e `random_state=42`. Pipeline único com limpeza, imputação, padronização, One-Hot Encoding e indicador de ausência de MESPRENAT. |
| **Métrica principal e justificativa** | Recall da classe positiva, com F2 como complemento. Cenário experimental de Recall mínimo de 70% para reduzir falsos negativos, buscando a maior Precision entre as alternativas avaliadas que atendiam ao cenário. Não se trata de meta clínica validada. |
| **Métricas no teste** | Accuracy 44,49%; Recall 73,98%; Precision 12,63%; F1 0,2158; F2 0,3753; Average Precision 0,2719; ROC-AUC 0,6407. A baixa Precision e o elevado número de falsos positivos são limitações relevantes. |
| **Limiar de decisão e faixas de risco** | Limiar binário 0,43. Faixas de score independentes da classe binária, com limites nos percentis 50 e 85 das predições OOF do treino: BAIXO abaixo de 0,4495018644184755; MEDIO a partir desse valor e abaixo de 0,5042154221007533; ALTO a partir de 0,5042154221007533. Limites exatos em `metadata.json`. |
| **Limitações conhecidas** | Base retrospectiva de um município e ano; desbalanceamento; baixa Precision; discriminação limitada; ausência de calibração e validação externa/clínica; sensibilidade a campos ausentes; diferenças entre dados históricos e validação da API. Detalhes abaixo. |
| **Usos indevidos** | Diagnóstico, triagem clínica, indicação de tratamento, negar ou postergar atendimento, decisão assistencial automática, interpretação do score como chance percentual, uso discriminatório e aplicação a outras populações como se houvesse validação externa. |

## Contagem de registros: modelo × governança

O modelo e o relatório de governança ([`docs/governanca.md`](governanca.md)) partem do mesmo arquivo de 120.786 linhas e chegam ao mesmo total:

- **Excluídos:** 5 duplicatas exatas e 1 registro sem peso.
- **Resultado:** 120.780 registros, com 10,32% de baixo peso.
- **Divisão do modelo:** 96.624 para treino (9.975 positivos) e 24.156 para teste (2.494 positivos), estratificada pela variável-alvo, com `random_state=42`.
- **Mantidos:** os 13 pesos fora de 300 a 6.500 g, que a governança só sinaliza para revisão.

Cada registro representa um nascimento na base, não necessariamente uma gestante distinta. A base original não é versionada no repositório.

## Treinamento e seleção

A variável-alvo `baixo_peso` é 1 para PESO inferior a 2.500 g e 0 para PESO igual ou superior a 2.500 g. Foram mantidos os atributos `FxEtPartur`, `ESTCIVMAE`, `ESCMAE2010`, `GRAVIDEZ`, `QTDGESTANT`, `QTDPARTNOR`, `QTDPARTCES`, `QTDFILVIVO`, `QTDFILMORT` e `MESPRENAT`.

O pipeline utiliza `FunctionTransformer` para limpeza e `ColumnTransformer` para aplicar imputação pela mediana e `StandardScaler` aos campos numéricos, imputação pela categoria `Ignorado` e `OneHotEncoder(handle_unknown="ignore")` aos categóricos. O indicador `MESPRENAT_AUSENTE` é criado internamente e encaminhado diretamente ao classificador.

Foram comparados DummyClassifier (baseline), Regressão Logística, Random Forest e versões balanceadas dos dois últimos, usando validação cruzada estratificada de cinco folds. A busca `RandomizedSearchCV` avaliou 20 configurações de Random Forest. A comparação de limiares utilizou cinco configurações candidatas e 91 limiares por configuração (455 combinações), com predições out-of-fold (OOF) do treinamento.

A configuração final de 100 árvores foi selecionada pelo compromisso entre Recall, Precision, falsos positivos e complexidade. No cenário escolhido, obteve Recall OOF de 0,7431, Precision de 0,1259 e F2 de 0,3752, com limiar 0,43. A alternativa otimizada de 300 árvores apresentou desempenho semelhante, mas maior complexidade. Não foi demonstrada superioridade estatística. A reutilização dos folds na seleção e otimização pode introduzir otimismo nas estimativas OOF.

## Avaliação final no teste reservado

| Métrica | Resultado |
|---|---:|
| Accuracy | 0,4449 |
| Recall | 0,7398 |
| Precision | 0,1263 |
| F1-score | 0,2158 |
| F2-score | 0,3753 |
| Average Precision (AP) | 0,2719 |
| ROC-AUC | 0,6407 |

O campo `pr_auc` dos metadados registra a Average Precision calculada no notebook.

### Matriz de confusão (limiar 0,43)

| Classe real | Previsto 0 | Previsto 1 |
|---|---:|---:|
| Sem baixo peso | 8.901 | 12.761 |
| Baixo peso | 649 | 1.845 |

O Recall de 73,98% corresponde a 1.845 dos 2.494 positivos reais identificados. A Precision de 12,63% significa que apenas 1.845 das 14.606 previsões positivas eram positivas reais. Houve 12.761 falsos positivos e 649 falsos negativos.

Apesar da comparação de algoritmos, balanceamento, hiperparâmetros e limiares, não foi obtida Precision elevada entre as alternativas avaliadas no cenário de Recall mínimo de 70%. A baixa Precision foi registrada de forma transparente como limitação, sem reajustar o modelo com base no teste. O desempenho não sustenta utilização assistencial.

## Score e faixas experimentais

O serviço retorna um score entre 0 e 1, calculado para a classe positiva pelo pipeline. Como o modelo foi balanceado e não foi calibrado, o score não deve ser apresentado como probabilidade ou percentual de chance.

| Faixa | Intervalo exato do score |
|---|---|
| BAIXO | 0 ≤ score < 0,4495018644184755 |
| MEDIO | 0,4495018644184755 ≤ score < 0,5042154221007533 |
| ALTO | 0,5042154221007533 ≤ score ≤ 1 |

Os limites foram definidos a partir dos percentis 50 e 85 das predições OOF do treinamento, após comparar os percentis 80, 85 e 90 para a faixa ALTO. A configuração anterior concentrava 60,93% dos registros em ALTO. O percentil 85 foi adotado como compromisso experimental entre concentração de positivos e cobertura, deixando aproximadamente 15% da referência OOF na faixa ALTO.

O limiar binário de 0,43 foi preservado. As faixas são categorias relativas de apresentação, não classes clínicas. Um score de 0,44 corresponde à classe binária 1 e à faixa BAIXO. O serviço `/predict` retorna a faixa, não a classe binária nem o limiar.

### Distribuição nas predições OOF do treinamento

| Faixa | Registros | Positivos | % da base | Proporção de positivos na faixa | % dos positivos capturados |
|---|---:|---:|---:|---:|---:|
| BAIXO | 48.261 | 3.446 | 49,95% | 7,14% | 34,55% |
| MEDIO | 33.869 | 3.243 | 35,05% | 9,58% | 32,51% |
| ALTO | 14.494 | 3.286 | 15,00% | 22,67% | 32,94% |
| Total | 96.624 | 9.975 | 100% | 10,32% | 100% |

### Distribuição no conjunto de teste

| Faixa | Registros | Positivos | % da base | Proporção de positivos na faixa | % dos positivos capturados |
|---|---:|---:|---:|---:|---:|
| BAIXO | 12.016 | 863 | 49,74% | 7,18% | 34,60% |
| MEDIO | 8.289 | 788 | 34,31% | 9,51% | 31,60% |
| ALTO | 3.851 | 843 | 15,94% | 21,89% | 33,80% |
| Total | 24.156 | 2.494 | 100% | 10,32% | 100% |

Percentuais arredondados. A proporção de positivos divide os positivos da faixa pelo número de registros dessa faixa; a captura divide os positivos da faixa por todos os positivos do conjunto.

Os nove indicadores comparados entre OOF e teste apresentaram diferenças absolutas inferiores a um ponto percentual, sem alteração dos limites ou do modelo. A faixa ALTO concentrou 33,80% dos positivos do teste; 66,20% permaneceram em BAIXO e MEDIO. Esse indicador não equivale ao Recall binário de 73,98%. A proximidade entre OOF e teste é descritiva e não comprova generalização externa.

## Explicabilidade e integração

O serviço real em [`ml/service/preditor.py`](../ml/service/preditor.py) carrega o pipeline e os limites do `metadata.json`. Utiliza `shap.TreeExplainer` sobre o classificador, após as transformações do pipeline, para explicar localmente a saída da classe positiva.

As contribuições SHAP das colunas transformadas são somadas com sinal por atributo original. As colunas geradas pelo OneHotEncoder retornam ao atributo de origem; `MESPRENAT_AUSENTE` é agregado a `MESPRENAT`. O serviço ordena as contribuições agregadas por magnitude absoluta e retorna os três fatores principais, com atributo, valor, impacto absoluto e direção (`AUMENTA` ou `REDUZ`). O impacto é expresso em pontos de score, não em porcentagem de chance.

Esses fatores explicam o comportamento do modelo para uma entrada específica; não demonstram causalidade. Os três fatores exibidos são um subconjunto da explicação e não necessariamente recompõem todo o score.

O contrato público está em [`ml/contrato_predict.md`](../ml/contrato_predict.md), versão 0.3. O serviço oferece `POST /predict`, `GET /health` e `GET /model/version`. O modo mock (`0.0.0-mock`) produz respostas fictícias para integração e não representa o modelo real. Os testes de contrato e inferência estão em [`ml/service/test_api.py`](../ml/service/test_api.py) e [`ml/tests/teste_inferencia.py`](../ml/tests/teste_inferencia.py).

## Limitações e cuidados

- **Desempenho:** baixa Precision, muitos falsos positivos, discriminação limitada e casos positivos fora da faixa ALTO. Não há calibração probabilística.
- **Representatividade:** dados retrospectivos de São Paulo em 2024, sem validação externa ou clínica. A disponibilidade real das informações durante o pré-natal não pode ser reconstruída perfeitamente.
- **Qualidade:** inconsistências obstétricas históricas foram mantidas provisoriamente. A API exige contagens inteiras de 0 a 15 e consistência entre partos anteriores e gestações; essas restrições não foram integralmente aplicadas no treino.
- **Equidade:** a exclusão de raça/cor por minimização não demonstra ausência de vieses. Não há avaliação de equidade por subgrupos demonstrada nos experimentos documentados.
- **Ausências:** em um registro fictício, GRAVIDEZ ausente alterou o score de 0,339087 para 0,732275 e MESPRENAT ausente alterou para 0,525467, ambos mudando de BAIXO para ALTO. No treino, GRAVIDEZ ausente tinha somente 8 registros (2 positivos), e MESPRENAT ausente ou inválido tinha 811 (225 positivos). A análise de um único registro não permite generalizar nem concluir causalidade. A ausência de informação não deve ser interpretada automaticamente como maior risco real.
- **Interface e API:** a interface exige o tipo de gravidez, mas o esquema da API de IA aceita `null` ou código 9 nesse campo. A validação técnica da entrada não elimina a sensibilidade do modelo. MESPRENAT ausente não permite distinguir ausência de acompanhamento de ausência de registro.
- **Faixas:** os limites são relativos aos scores do treino e sua distribuição pode mudar em outros dados. Não são categorias clínicas validadas.

Possíveis trabalhos futuros incluem investigar atributos disponíveis antes do nascimento, estratégias de modelagem, calibração em dados próprios para esse fim, desempenho por subgrupos, estabilidade diante de ausências e validação externa em outros períodos e populações. Essas atividades não foram apresentadas como concluídas.

## Referências internas e reprodução

- [`ml/modelagem.md`](../ml/modelagem.md): metodologia, métricas, avaliação das faixas e limitações.
- [`ml/artifacts/metadata.json`](../ml/artifacts/metadata.json): versão, hiperparâmetros, limites exatos e métricas.
- [`ml/notebooks/03_treinamento_modelos.ipynb`](../ml/notebooks/03_treinamento_modelos.ipynb): treinamento e seleção.
- [`ml/notebooks/04_avaliacao_faixas_teste.ipynb`](../ml/notebooks/04_avaliacao_faixas_teste.ipynb): avaliação complementar sem novo treinamento.
- [`ml/selecao_atributos.md`](../ml/selecao_atributos.md): seleção e prevenção de vazamento.
- [`docs/governanca.md`](governanca.md): governança e qualidade dos dados.

O pipeline exportado foi validado por inferência independente e a avaliação complementar reproduziu as métricas originais e a matriz de confusão. A reprodução integral em ambiente novo e a validação clínica são questões distintas; não se deve inferir sua conclusão a partir desses testes.
