from datetime import date, timedelta

import pandas as pd
import streamlit as st

import api
import sessao

FAIXAS = {None: "Todas", "BAIXO": "Baixo", "MEDIO": "Médio", "ALTO": "Alto"}

st.title("Auditoria das predições")

if sessao.perfil() != sessao.PERFIL_GESTOR:
    st.error("Esta tela é exclusiva do perfil gestor/auditor.")
    st.stop()


@st.cache_data(ttl=300, show_spinner=False)
def carregar_usuarios(token):
    """Lista de usuários para o filtro, guardada por 5 minutos."""
    return api.listar_usuarios(token)


def data_local(instante):
    """Instante ISO (UTC) -> texto no horário de Brasília."""
    return pd.to_datetime(instante, utc=True).tz_convert("America/Sao_Paulo").strftime("%d/%m/%Y %H:%M")


try:
    usuarios = carregar_usuarios(sessao.token())
except api.ApiErro as erro:
    sessao.mostrar_erro(erro)
    usuarios = []
nomes = {u["id"]: u["nome"] + ("" if u.get("ativo", True) else " (inativo)") for u in usuarios}


def nome(usuario_id):
    return nomes.get(usuario_id, f"Usuário {usuario_id}")


try:
    pendentes = api.listar_revisoes(sessao.token(), status="PENDENTE")
except api.ApiErro as erro:
    sessao.mostrar_erro(erro)
    pendentes = {"content": [], "totalElements": 0}

aba_historico, aba_revisoes = st.tabs([
    "Histórico de predições",
    f"Pedidos de revisão ({pendentes.get('totalElements', 0)} pendentes)",
])

with aba_historico:
    hoje = date.today()
    with st.form("filtros"):
        c1, c2, c3 = st.columns([2, 1.5, 1])
        periodo = c1.date_input("Período", value=(hoje - timedelta(days=30), hoje), max_value=hoje, format="DD/MM/YYYY")
        usuario_id = c2.selectbox("Usuário", [None, *nomes], format_func=lambda i: "Todos" if i is None else nomes[i])
        faixa = c3.selectbox("Faixa de risco", list(FAIXAS), format_func=FAIXAS.get)
        st.form_submit_button("Filtrar", icon=":material/filter_alt:")

    # Enquanto o usuário escolhe o intervalo, o seletor pode devolver só a data inicial.
    inicio, fim = (periodo[0], periodo[-1]) if isinstance(periodo, (tuple, list)) and periodo else (None, None)

    try:
        pagina = api.listar_predicoes(sessao.token(), inicio, fim, usuario_id, faixa)
        # A tabela mostra só as 50 mais recentes; o total de risco alto vem da API, para o período inteiro.
        if faixa is None:
            total_alto = api.listar_predicoes(sessao.token(), inicio, fim, usuario_id, "ALTO", tamanho=1)["totalElements"]
        else:
            total_alto = pagina.get("totalElements", 0) if faixa == "ALTO" else 0
    except api.ApiErro as erro:
        sessao.mostrar_erro(erro)
        st.stop()

    itens = pagina.get("content", [])
    total = pagina.get("totalElements", len(itens))

    m1, m2, m3 = st.columns(3)
    m1.metric("Predições no período", total)
    m2.metric("Risco alto no período", total_alto)
    m3.metric("Revisões pendentes", pendentes.get("totalElements", 0))

    if not itens:
        st.info("Nenhuma predição encontrada com esses filtros.")
    else:
        tabela = pd.DataFrame(itens)
        tabela = pd.DataFrame({
            "Nº": tabela["id"],
            "Data e hora": tabela["criadoEm"].map(data_local),
            # A API devolve só o usuarioId; o nome vem da lista de usuários carregada para o filtro.
            "Usuário": tabela["usuarioId"].map(nome),
            "Faixa de risco": tabela["faixaRisco"].map(FAIXAS).fillna(tabela["faixaRisco"]),
            "Pontuação": tabela["score"].round(2),
            "Versão do modelo": tabela["versaoModelo"],
            "Revisão pendente": tabela["revisaoSolicitada"].map({True: "Sim", False: "Não"}),
        })
        st.dataframe(tabela, hide_index=True, width="stretch")

        if total > len(itens):
            st.caption(f"Mostrando as {len(itens)} predições mais recentes de {total}. Use os filtros para refinar.")

with aba_revisoes:
    st.write(
        "Pedidos de revisão humana feitos pelos operadores (LGPD, art. 20). Analise a predição e registre o "
        "parecer: ele fica guardado com o seu nome, a data e a hora."
    )
    aviso = st.session_state.pop("revisao_respondida", None)
    if aviso:
        st.success(aviso)

    if not pendentes.get("content"):
        st.info("Nenhum pedido de revisão pendente.")

    for revisao in pendentes.get("content", []):
        with st.container(border=True):
            st.markdown(
                f"**Predição nº {revisao['predicaoId']}** · risco {FAIXAS.get(revisao['faixaRisco'], revisao['faixaRisco']).lower()} "
                f"(pontuação {f"{revisao['score']:.2f}".replace(".", ",")})"
            )
            st.caption(f"Pedido por {nome(revisao['solicitanteId'])} em {data_local(revisao['solicitadoEm'])}")
            st.markdown(f"**Motivo:** {revisao['motivo']}")
            with st.form(f"revisao_{revisao['id']}"):
                parecer = st.text_area(
                    "Parecer", max_chars=2000, key=f"parecer_{revisao['id']}",
                    help="Explique a decisão sem incluir nome ou dados que identifiquem a gestante.",
                )
                responder = st.form_submit_button("Registrar resposta")
            if responder and not parecer.strip():
                st.error("Escreva o parecer antes de registrar a resposta.")
            elif responder:
                try:
                    api.concluir_revisao(sessao.token(), revisao["id"], parecer.strip())
                    st.session_state["revisao_respondida"] = f"Resposta registrada para a predição nº {revisao['predicaoId']}."
                    st.rerun()
                except api.ApiErro as erro:
                    sessao.mostrar_erro(erro)

    with st.expander("Pedidos já respondidos"):
        try:
            respondidos = api.listar_revisoes(sessao.token(), status="CONCLUIDA", tamanho=20).get("content", [])
        except api.ApiErro as erro:
            sessao.mostrar_erro(erro)
            respondidos = []
        if not respondidos:
            st.caption("Nenhum pedido respondido ainda.")
        for revisao in respondidos:
            st.markdown(
                f"**Predição nº {revisao['predicaoId']}** · respondido por {nome(revisao['revisorId'])} "
                f"em {data_local(revisao['concluidaEm'])}  \n"
                f"Motivo: {revisao['motivo']}  \nParecer: {revisao['parecer']}"
            )
