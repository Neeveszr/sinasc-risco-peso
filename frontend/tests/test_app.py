"""Testes das telas em modo demonstração (sem API).

Rodar a partir da pasta frontend/:  python -m pytest
"""

import os
import sys
from pathlib import Path

os.environ["API_MOCK"] = "1"
PASTA = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(PASTA))

from streamlit.testing.v1 import AppTest  # noqa: E402

import campos  # noqa: E402

APP = str(PASTA / "app.py")


def entrar(email):
    at = AppTest.from_file(APP, default_timeout=30).run()
    at.text_input[0].input(email)
    at.text_input[1].input("qualquer-senha")
    at.button[0].click().run()
    assert not at.exception
    return at


def botao(at, rotulo):
    return next(b for b in at.button if b.label == rotulo)


def textos(at):
    return " ".join(e.value for e in [*at.markdown, *at.title, *at.header, *at.subheader, *at.caption] if isinstance(e.value, str))


def test_login_vazio_mostra_erro():
    at = AppTest.from_file(APP).run()
    at.button[0].click().run()
    assert any("Informe e-mail e senha" in e.value for e in at.error)


def test_operador_ve_formulario_e_nao_ve_auditoria():
    at = entrar("operador@ubs.sp.gov.br")
    assert at.title[0].value == "Nova predição"
    assert "Auditoria" not in textos(at)


def test_predicao_gemelar_gera_risco_alto_e_permite_revisao():
    at = entrar("operador@ubs.sp.gov.br")
    at.selectbox(key="tipoGravidez").select(2)
    botao(at, "Calcular risco").click().run()
    assert not at.exception
    assert at.title[0].value == "Resultado"
    assert "Risco alto" in at.header[0].value
    assert any("apoio à decisão" in w.value for w in at.warning)

    botao(at, "Solicitar revisão humana").click().run()
    assert any("Informe o motivo" in e.value for e in at.error)
    assert not at.success

    at.text_area[0].input("Resultado diferente da avaliação clínica")
    botao(at, "Solicitar revisão humana").click().run()
    assert any("Revisão humana solicitada" in s.value for s in at.success)


def test_resultado_mostra_pontuacao_e_nunca_chance():
    at = entrar("operador@ubs.sp.gov.br")
    at.selectbox(key="tipoGravidez").select(1)
    botao(at, "Calcular risco").click().run()
    assert not at.exception
    assert at.metric[0].label == "Pontuação do modelo (de 0 a 1)"
    assert "%" not in at.metric[0].value
    assert "chance" not in textos(at).lower().replace("não é a chance", "")


def test_tipo_de_gravidez_e_obrigatorio():
    at = entrar("operador@ubs.sp.gov.br")
    assert at.selectbox(key="tipoGravidez").value is None
    botao(at, "Calcular risco").click().run()
    assert any("Tipo de gravidez: selecione" in e.value for e in at.error)
    assert at.title[0].value == "Nova predição"


def test_partos_maior_que_gestacoes_e_rejeitado():
    at = entrar("operador@ubs.sp.gov.br")
    at.selectbox(key="tipoGravidez").select(1)
    at.number_input(key="partosNormais").set_value(2)
    botao(at, "Calcular risco").click().run()
    assert any("não pode ser maior" in e.value for e in at.error)
    assert at.title[0].value == "Nova predição"


def test_gestor_ve_auditoria_com_historico():
    at = entrar("gestor@ubs.sp.gov.br")
    assert at.title[0].value == "Auditoria das predições"
    assert len(at.dataframe) == 1
    assert at.metric[0].value != "0"


def test_gestor_filtra_auditoria_por_usuario_pelo_nome():
    at = entrar("gestor@ubs.sp.gov.br")
    filtro = next(s for s in at.selectbox if s.label == "Usuário")
    assert filtro.format_func(None) == "Todos"
    filtro.select(2)  # Operador Demo
    botao(at, "Filtrar").click().run()
    assert not at.exception
    usuarios = set(at.dataframe[0].value["Usuário"])
    assert usuarios == {"Operador Demo"}


def test_privacidade_fala_em_hash_e_nao_em_criptografia():
    at = entrar("operador@ubs.sp.gov.br")
    at.switch_page("paginas/privacidade.py").run()
    texto = textos(at)
    assert "hash (BCrypt)" in texto
    assert "criptografada" not in texto


def test_validacao_regras_basicas():
    base = {c["api"]: 0 for c in campos.CONTAGENS} | {"mesInicioPrenatal": 2, "tipoGravidez": 1}
    assert campos.validar(base) == []
    assert campos.validar(base | {"mesInicioPrenatal": None}) == []
    assert campos.validar(base | {"faixaEtaria": None, "estadoCivil": None, "escolaridade": None}) == []
    assert campos.validar(base | {"tipoGravidez": None})
    assert campos.validar(base | {"mesInicioPrenatal": 10})
    assert campos.validar(base | {"partosCesareos": 16, "gestacoesAnteriores": 16})


def test_faixas_do_mock_seguem_os_limites_do_modelo():
    import mock

    assert mock._faixa(0.44) == "BAIXO"  # acima do limiar 0,43 da classe, mas a faixa é BAIXO
    assert mock._faixa(mock.LIMITE_MEDIO) == "MEDIO"
    assert mock._faixa(mock.LIMITE_ALTO) == "ALTO"


def test_resultado_mostra_fator_com_o_valor_do_formulario():
    at = entrar("operador@ubs.sp.gov.br")
    at.selectbox(key="tipoGravidez").select(2)
    botao(at, "Calcular risco").click().run()
    assert "Tipo de gravidez: Dupla (gêmeos)" in textos(at)


def test_descrever_fator():
    assert campos.descrever_fator({"campo": "tipoGravidez", "valor": 2}) == "Tipo de gravidez: Dupla (gêmeos)"
    assert campos.descrever_fator({"campo": "tipoGravidez", "valor": None}) == "Tipo de gravidez: não informado"
    assert campos.descrever_fator({"campo": "mesInicioPrenatal", "valor": None}).endswith("não iniciado ou não informado")
    assert campos.descrever_fator({"campo": "mesInicioPrenatal", "valor": 3}).endswith("3º mês")
    assert campos.descrever_fator({"campo": "filhosVivos", "valor": 1}) == "Filhos vivos: 1"
    assert campos.descrever_fator({"campo": "outro", "rotulo": "Outro", "valor": "x"}) == "Outro: x"


class _Resposta:
    def __init__(self, corpo, status=200):
        self.corpo, self.status_code = corpo, status
        self.ok = status < 400
        self.content = b"x"

    def json(self):
        return self.corpo


def _api_real(monkeypatch, respostas):
    """api.py fora do modo demo, com o requests trocado por respostas prontas."""
    import api

    chamadas = []

    def falso(metodo, url, **kwargs):
        chamadas.append((metodo, url.removeprefix(api.config.API_URL), kwargs))
        return respostas.pop(0)

    monkeypatch.setattr(api.config, "MODO_DEMO", False)
    monkeypatch.setattr(api.requests, "request", falso)
    return api, chamadas


def test_criar_predicao_salva_o_registro_e_depois_pede_a_predicao(monkeypatch):
    predicao = {"id": 5, "registroAnaliseId": 7, "usuarioId": 2, "score": 0.6, "faixaRisco": "ALTO",
                "fatores": [], "versaoModelo": "1.0.0", "criadoEm": "2026-11-29T12:00:00Z"}
    api, chamadas = _api_real(monkeypatch, [_Resposta({"id": 7}, 201), _Resposta(predicao, 201)])

    resultado = api.criar_predicao("tok", {"tipoGravidez": 1})

    assert [(m, c) for m, c, _ in chamadas] == [("POST", "/api/registros"), ("POST", "/api/registros/7/predicoes")]
    assert chamadas[0][2]["json"] == {"tipoGravidez": 1}
    assert resultado["revisaoSolicitada"] is False


def test_listar_predicoes_manda_faixa_e_datas_como_instante(monkeypatch):
    from datetime import date

    api, chamadas = _api_real(monkeypatch, [_Resposta({"content": [{"id": 1}], "totalElements": 1})])

    pagina = api.listar_predicoes("tok", date(2026, 11, 1), date(2026, 11, 29), 3, "ALTO")

    params = chamadas[0][2]["params"]
    assert params["faixaRisco"] == "ALTO" and "faixa" not in params
    assert params["inicio"] == "2026-11-01T03:00:00Z"            # 00:00 em Brasília
    assert params["fim"].startswith("2026-11-30T02:59:59")        # 23:59:59 em Brasília
    assert params["usuarioId"] == 3
    assert pagina["content"][0]["revisaoSolicitada"] is False


def test_erro_de_validacao_mostra_o_rotulo_do_campo(monkeypatch):
    corpo = {"detail": "Dados de entrada inválidos", "erros": [{"campo": "mesInicioPrenatal", "mensagem": "deve ser de 1 a 9"}]}
    api, _ = _api_real(monkeypatch, [_Resposta(corpo, 422)])

    try:
        api.criar_predicao("tok", {})
        raise AssertionError("deveria ter dado erro")
    except api.ApiErro as erro:
        assert erro.status == 422
        assert erro.erros == ["Mês da gestação em que o pré-natal começou: deve ser de 1 a 9"]


def test_gestor_responde_pedido_de_revisao():
    at = entrar("gestor@ubs.sp.gov.br")
    pendentes_antes = at.metric[2].value
    assert int(pendentes_antes) > 0

    botao(at, "Registrar resposta").click().run()
    assert any("Escreva o parecer" in e.value for e in at.error)

    parecer = next(t for t in at.text_area if t.label == "Parecer")
    parecer.input("Mantido: dados conferidos com a equipe.")
    botao(at, "Registrar resposta").click().run()
    assert not at.exception
    assert any("Resposta registrada" in s.value for s in at.success)
    assert int(at.metric[2].value) == int(pendentes_antes) - 1
    assert "Mantido: dados conferidos com a equipe." in textos(at)


def test_metrica_risco_alto_conta_o_periodo_inteiro():
    import mock

    at = entrar("gestor@ubs.sp.gov.br")
    pagina = mock.listar_predicoes({"faixaRisco": "ALTO", "size": 1})
    assert at.metric[1].label == "Risco alto no período"
    assert int(at.metric[1].value) <= pagina["totalElements"]
    assert int(at.metric[1].value) > 0


def test_mock_de_revisao_segue_as_regras_do_back_end():
    import api
    import mock

    predicao = mock.criar_predicao({"tipoGravidez": 1})
    mock.solicitar_revisao(predicao["id"], "motivo")
    revisao = next(r for r in mock.listar_revisoes({"status": "PENDENTE"})["content"] if r["predicaoId"] == predicao["id"])
    for parecer, status in (("  ", 422), ("ok", None), ("de novo", 409)):
        try:
            mock.concluir_revisao(revisao["id"], parecer, {"id": 1})
            assert status is None
        except api.ApiErro as erro:
            assert erro.status == status
    assert predicao["revisaoSolicitada"] is False
