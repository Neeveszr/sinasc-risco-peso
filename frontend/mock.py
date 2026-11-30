"""Respostas fictícias para o modo demonstração (API_MOCK=1).

Nada aqui é o modelo real: as regras abaixo só imitam o formato da resposta
para desenvolver e testar as telas. A tela mostra um aviso de demonstração.
"""

import random
from datetime import datetime, timedelta, timezone

VERSAO_DEMO = "demo"

_USUARIOS = {
    "operador": {"id": 2, "nome": "Operador Demo", "perfil": "OPERADOR"},
    "gestor": {"id": 1, "nome": "Gestor Demo", "perfil": "GESTOR_AUDITOR"},
}

_historico = []
_revisoes = []
_proximo_id = 1
_populado = False


def _erro(status, mensagem):
    from api import ApiErro  # import aqui dentro: api.py importa este módulo

    return ApiErro(status, mensagem)


def usuario_do_token(token):
    """No modo demo o token é só 'demo-operador' ou 'demo-gestor'."""
    return _USUARIOS["gestor"] if token == "demo-gestor" else _USUARIOS["operador"]


def login(email, senha):
    if not email or not senha:
        raise _erro(401, "E-mail ou senha inválidos")
    chave = "gestor" if email.strip().lower().startswith("gestor") else "operador"
    usuario = dict(_USUARIOS[chave], email=email.strip().lower(), ativo=True)
    return {"token": f"demo-{chave}", "tipo": "Bearer", "expiraEmMinutos": 120, "usuario": usuario}


def listar_usuarios():
    return sorted(_USUARIOS.values(), key=lambda u: u["nome"])


# Limites das faixas do modelo 1.0.0 (ml/artifacts/metadata.json, percentis 50 e 85).
LIMITE_MEDIO = 0.4495
LIMITE_ALTO = 0.5042


def _faixa(score):
    if score < LIMITE_MEDIO:
        return "BAIXO"
    if score < LIMITE_ALTO:
        return "MEDIO"
    return "ALTO"


def _calcular(dados):
    # Pesos inventados, só para o score cair na mesma escala do modelo real:
    # um caso comum fica perto de 0,34, e gêmeos ou tipo de gravidez não informado vão para ALTO.
    contribuicoes = []

    gravidez = dados.get("tipoGravidez")
    if gravidez == 2:
        contribuicoes.append(("tipoGravidez", 0.50))
    elif gravidez == 3:
        contribuicoes.append(("tipoGravidez", 0.55))
    elif gravidez is None:
        contribuicoes.append(("tipoGravidez", 0.39))

    mes = dados.get("mesInicioPrenatal")
    if mes is None:
        contribuicoes.append(("mesInicioPrenatal", 0.19))
    elif mes >= 4:
        contribuicoes.append(("mesInicioPrenatal", 0.05))
    else:
        contribuicoes.append(("mesInicioPrenatal", -0.02))

    faixa = dados.get("faixaEtaria")
    if faixa in ("10-14", "15-19"):
        contribuicoes.append(("faixaEtaria", 0.04))
    elif faixa in ("40-44", "45-49", ">=50"):
        contribuicoes.append(("faixaEtaria", 0.05))

    if (dados.get("perdasFetais") or 0) >= 1:
        contribuicoes.append(("perdasFetais", 0.03))

    score = min(0.99, max(0.01, 0.34 + sum(v for _, v in contribuicoes)))
    contribuicoes.sort(key=lambda c: abs(c[1]), reverse=True)
    # Mesmo formato do back-end (FatorExplicacao): campo, rotulo, valor, impacto e direcao.
    fatores = [
        {"campo": c, "rotulo": _ROTULOS_API[c], "valor": dados.get(c),
         "impacto": round(abs(v), 3), "direcao": "AUMENTA" if v > 0 else "REDUZ"}
        for c, v in contribuicoes[:3]
    ]
    return round(score, 3), fatores


# Rótulos que o back-end manda em cada fator (CampoModelo.java).
_ROTULOS_API = {
    "tipoGravidez": "Tipo de gravidez",
    "mesInicioPrenatal": "Início do pré-natal",
    "faixaEtaria": "Faixa etária",
    "perdasFetais": "Perdas fetais",
}


def criar_predicao(dados, usuario=None):
    global _proximo_id
    score, fatores = _calcular(dados)
    usuario = usuario or _USUARIOS["operador"]
    # Mesmo formato do PredicaoResponse do back-end, mais revisaoSolicitada.
    predicao = {
        "id": _proximo_id,
        "registroAnaliseId": _proximo_id,
        "usuarioId": usuario["id"],
        "score": score,
        "faixaRisco": _faixa(score),
        "fatores": fatores,
        "versaoModelo": VERSAO_DEMO,
        "criadoEm": datetime.now(timezone.utc).isoformat(),
        "revisaoSolicitada": False,
    }
    _proximo_id += 1
    _historico.append(predicao)
    return predicao


def solicitar_revisao(predicao_id, motivo):
    # Mesmas regras do back-end: motivo obrigatório e uma revisão pendente por predição.
    if not (motivo or "").strip():
        raise _erro(400, "O motivo da revisão é obrigatório.")
    for predicao in _historico:
        if predicao["id"] == predicao_id:
            if predicao["revisaoSolicitada"]:
                raise _erro(409, "Já existe uma revisão pendente para esta predição.")
            _abrir_revisao(predicao, motivo.strip())
            return {"predicaoId": predicao_id, "status": "PENDENTE", "motivo": motivo.strip()}
    raise _erro(404, f"Predição {predicao_id} não encontrada")


def _abrir_revisao(predicao, motivo, solicitado_em=None):
    # Mesmo formato do RevisaoDetalhe do back-end.
    predicao["revisaoSolicitada"] = True
    _revisoes.append({
        "id": len(_revisoes) + 1,
        "predicaoId": predicao["id"],
        "solicitanteId": predicao["usuarioId"],
        "motivo": motivo,
        "status": "PENDENTE",
        "solicitadoEm": solicitado_em or datetime.now(timezone.utc).isoformat(),
        "revisorId": None,
        "parecer": None,
        "concluidaEm": None,
        "score": predicao["score"],
        "faixaRisco": predicao["faixaRisco"],
    })


def listar_revisoes(params):
    _garantir_historico()
    itens = [r for r in _revisoes if "status" not in params or r["status"] == params["status"]]
    if params.get("status") == "CONCLUIDA":
        itens.sort(key=lambda r: r["concluidaEm"], reverse=True)
    else:
        itens.sort(key=lambda r: r["solicitadoEm"])
    pagina, tamanho = params.get("page", 0), params.get("size", 50)
    return {"content": itens[pagina * tamanho:(pagina + 1) * tamanho], "totalElements": len(itens)}


def concluir_revisao(revisao_id, parecer, usuario):
    # Mesmas regras do back-end: parecer obrigatório e só responde uma vez.
    if not (parecer or "").strip():
        raise _erro(422, "O parecer é obrigatório.")
    for revisao in _revisoes:
        if revisao["id"] == revisao_id:
            if revisao["status"] == "CONCLUIDA":
                raise _erro(409, "Este pedido de revisão já foi respondido.")
            revisao.update(status="CONCLUIDA", revisorId=usuario["id"], parecer=parecer.strip(),
                           concluidaEm=datetime.now(timezone.utc).isoformat())
            for predicao in _historico:
                if predicao["id"] == revisao["predicaoId"]:
                    predicao["revisaoSolicitada"] = False
            return revisao
    raise _erro(404, "Pedido de revisão não encontrado.")


def _popular():
    """Histórico inicial fictício, sempre igual (semente fixa)."""
    gerador = random.Random(42)
    agora = datetime.now(timezone.utc)
    for _ in range(40):
        dados = {
            "tipoGravidez": gerador.choices([1, 2, 3], weights=[96, 3, 1])[0],
            "mesInicioPrenatal": gerador.choice([1, 2, 2, 3, 4, 6, None]),
            "faixaEtaria": gerador.choice(["15-19", "20-24", "25-29", "30-34", "35-39", "40-44"]),
            "perdasFetais": gerador.choice([0, 0, 0, 1]),
        }
        usuario = gerador.choice(list(_USUARIOS.values()))
        predicao = criar_predicao(dados, usuario)
        predicao["criadoEm"] = (agora - timedelta(days=gerador.randint(0, 30), minutes=gerador.randint(0, 1440))).isoformat()
        if gerador.random() < 0.15:
            _abrir_revisao(predicao, "Resultado diferente da avaliação da equipe.", predicao["criadoEm"])


def _garantir_historico():
    global _populado
    if not _populado:
        _popular()
        _populado = True


def listar_predicoes(params):
    _garantir_historico()

    def instante(texto):
        return datetime.fromisoformat(texto.replace("Z", "+00:00"))

    # Mesmos filtros do back-end: inicio e fim são instantes (inclusivos), faixaRisco e usuarioId exatos.
    def manter(p):
        criado = instante(p["criadoEm"])
        return (
            ("inicio" not in params or criado >= instante(params["inicio"]))
            and ("fim" not in params or criado <= instante(params["fim"]))
            and ("usuarioId" not in params or p["usuarioId"] == params["usuarioId"])
            and ("faixaRisco" not in params or p["faixaRisco"] == params["faixaRisco"])
        )

    itens = sorted(filter(manter, _historico), key=lambda p: p["criadoEm"], reverse=True)
    pagina, tamanho = params.get("page", 0), params.get("size", 50)
    conteudo = itens[pagina * tamanho:(pagina + 1) * tamanho]
    return {"content": conteudo, "totalElements": len(itens), "number": pagina, "size": tamanho}
