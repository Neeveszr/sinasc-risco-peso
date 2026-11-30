import pandas as pd
import streamlit as st

import api
import campos
import sessao

FAIXAS = {
    "BAIXO": ("Risco baixo", "green", "Manter o acompanhamento pré-natal de rotina."),
    "MEDIO": ("Risco médio", "orange", "Reforçar o acompanhamento e observar os fatores abaixo."),
    "ALTO": ("Risco alto", "red", "Priorizar esta gestante no acompanhamento da equipe."),
}

# O que cada faixa significou nos dados de treino do modelo 1.0.0 (ml/artifacts/metadata.json,
# "avaliacao_faixas_oof"): de cada 100 gestantes na faixa, quantas tiveram bebê com baixo peso.
# Só vale para essa versão; se o modelo mudar, os números mudam.
REFERENCIA_FAIXAS = {
    "1.0.0": {"BAIXO": 7, "MEDIO": 10, "ALTO": 23},
}
MEDIA_GERAL = 10

st.title("Resultado")

resultado = st.session_state.get("ultimo_resultado")
if not resultado:
    st.info("Nenhuma predição feita nesta sessão.")
    st.page_link("paginas/predicao.py", label="Fazer uma predição", icon=":material/edit_note:")
    st.stop()

titulo, cor, orientacao = FAIXAS.get(resultado["faixaRisco"], (resultado["faixaRisco"], "gray", ""))
st.header(f":{cor}[{titulo}]")
st.write(orientacao)

referencia = REFERENCIA_FAIXAS.get(resultado.get("versaoModelo"), {}).get(resultado["faixaRisco"])
if referencia is not None:
    st.write(
        f"Nos dados usados para treinar o modelo, de cada 100 gestantes nesta faixa, cerca de **{referencia}** "
        f"tiveram bebê com baixo peso (a média geral foi de {MEDIA_GERAL} em cada 100)."
    )

st.metric(
    "Pontuação do modelo (de 0 a 1)", f"{resultado['score']:.2f}".replace(".", ","),
    help="Serve para ordenar as gestantes por risco e definir a faixa. "
         "Não é a chance de o bebê nascer com baixo peso.",
)

st.subheader("O que mais pesou nesta avaliação")
fatores = resultado.get("fatores") or []
if not fatores:
    st.caption("O modelo não informou fatores para esta predição.")
for fator in fatores:
    aumenta = fator.get("direcao") == "AUMENTA"
    seta = ":material/arrow_upward:" if aumenta else ":material/arrow_downward:"
    efeito = "aumenta o risco" if aumenta else "reduz o risco"
    st.markdown(f"{seta} **{campos.descrever_fator(fator)}** ({efeito})")

criado = pd.Timestamp(resultado["criadoEm"]).tz_convert("America/Sao_Paulo")
st.caption(f"Predição nº {resultado['id']} · {criado:%d/%m/%Y %H:%M} · versão do modelo: {resultado['versaoModelo']}")

st.warning(
    "**Este resultado é um apoio à decisão.** Ele estima um risco a partir de dados de nascimentos "
    "anteriores e não substitui a avaliação da equipe de saúde. Nenhuma conduta deve ser tomada só com base nele.",
    icon=":material/medical_information:",
)

st.subheader("Revisão humana")
if resultado.get("revisaoSolicitada"):
    st.success("Revisão humana solicitada. Um profissional responsável vai analisar esta predição.")
else:
    st.write("Se o resultado parecer incorreto ou precisar de análise, peça a revisão de um profissional.")
    with st.form("revisao"):
        motivo = st.text_area(
            "Motivo", max_chars=500,
            help="Descreva o motivo sem incluir nome ou dados que identifiquem a gestante.",
        )
        solicitar = st.form_submit_button("Solicitar revisão humana")
    if solicitar and not motivo.strip():
        st.error("Informe o motivo da revisão.")
    elif solicitar:
        try:
            api.solicitar_revisao(sessao.token(), resultado["id"], motivo.strip())
            resultado["revisaoSolicitada"] = True
            st.rerun()
        except api.ApiErro as erro:
            sessao.mostrar_erro(erro)
