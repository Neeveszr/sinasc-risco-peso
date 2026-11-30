"""Cliente da API Spring Boot.

Todas as chamadas do front passam por aqui. Em modo demonstração (API_MOCK=1),
as funções devolvem respostas fictícias de mock.py com o mesmo formato.

Rotas usadas:
- POST /api/auth/login                    -> login (Rodolfo)
- GET  /api/usuarios                      -> filtro da Auditoria (Rodolfo)
- POST /api/registros                     -> salva os 10 atributos (Carlos)
- POST /api/registros/{id}/predicoes      -> chama o modelo e grava a predição (Carlos)
- GET  /api/predicoes                     -> histórico com filtros e paginação, gestor/auditor (Carlos)
- POST /api/predicoes/{id}/revisao        -> pedido de revisão humana (Carlos)
- GET  /api/revisoes                      -> fila de pedidos de revisão, gestor/auditor
- PUT  /api/revisoes/{id}/conclusao       -> resposta do gestor ao pedido (parecer)
"""

from datetime import datetime, time, timezone
from zoneinfo import ZoneInfo

import requests

import campos
import config
import mock

# O usuário escolhe o período em dias do horário de Brasília; a API filtra por instante (UTC).
FUSO = ZoneInfo("America/Sao_Paulo")


class ApiErro(Exception):
    """Erro devolvido pela API (formato RFC 7807) ou falha de conexão."""

    def __init__(self, status, mensagem, erros=None):
        super().__init__(mensagem)
        self.status = status
        self.mensagem = mensagem
        self.erros = erros or []


def _requisicao(metodo, caminho, token=None, json=None, params=None):
    cabecalhos = {"Authorization": f"Bearer {token}"} if token else {}
    try:
        resposta = requests.request(
            metodo,
            f"{config.API_URL}{caminho}",
            headers=cabecalhos,
            json=json,
            params=params,
            timeout=config.API_TIMEOUT,
        )
    except requests.RequestException:
        raise ApiErro(0, "Não foi possível conectar à API. Tente novamente em instantes.")

    if resposta.ok:
        return resposta.json() if resposta.content else None

    try:
        corpo = resposta.json()
    except ValueError:
        corpo = {}
    mensagem = corpo.get("detail") or corpo.get("title") or f"Erro {resposta.status_code} na API."
    erros = [
        f"{campos.ROTULOS.get(e.get('campo'), e.get('campo'))}: {e.get('mensagem')}"
        for e in corpo.get("erros", [])
    ]
    raise ApiErro(resposta.status_code, mensagem, erros)


def login(email, senha):
    """Devolve {token, tipo, expiraEmMinutos, usuario: {id, nome, email, perfil, ...}}."""
    if config.MODO_DEMO:
        return mock.login(email, senha)
    return _requisicao("POST", "/api/auth/login", json={"email": email, "senha": senha})


def _instante(dia, fim_do_dia=False):
    """Data local (Brasília) -> instante ISO em UTC, no início ou no fim do dia."""
    hora = time.max if fim_do_dia else time.min
    return datetime.combine(dia, hora, FUSO).astimezone(timezone.utc).isoformat().replace("+00:00", "Z")


def _completar(predicao):
    """Campos que a tela usa e a API pode não mandar."""
    predicao.setdefault("revisaoSolicitada", False)
    return predicao


def criar_predicao(token, dados):
    """Salva o registro com os 10 atributos, pede a predição e devolve a predição gravada.

    São duas chamadas: o back-end valida e guarda o registro, depois chama o modelo.
    Se o modelo falhar (503), o registro fica salvo sem predição e a tela mostra o erro.
    """
    if config.MODO_DEMO:
        return mock.criar_predicao(dados, mock.usuario_do_token(token))
    registro = _requisicao("POST", "/api/registros", token, json=dados)
    predicao = _requisicao("POST", f"/api/registros/{registro['id']}/predicoes", token)
    return _completar(predicao)


def solicitar_revisao(token, predicao_id, motivo):
    if config.MODO_DEMO:
        return mock.solicitar_revisao(predicao_id, motivo)
    return _requisicao("POST", f"/api/predicoes/{predicao_id}/revisao", token, json={"motivo": motivo})


def listar_revisoes(token, status=None, pagina=0, tamanho=50):
    """Pedidos de revisão humana (só gestor/auditor). status: PENDENTE, CONCLUIDA ou None (todos)."""
    params = {"page": pagina, "size": tamanho}
    if status:
        params["status"] = status
    if status == "CONCLUIDA":
        params["sort"] = "concluidaEm,desc"
    if config.MODO_DEMO:
        return mock.listar_revisoes(params)
    return _requisicao("GET", "/api/revisoes", token, params=params)


def concluir_revisao(token, revisao_id, parecer):
    """Registra o parecer do gestor/auditor e encerra o pedido."""
    if config.MODO_DEMO:
        return mock.concluir_revisao(revisao_id, parecer, mock.usuario_do_token(token))
    return _requisicao("PUT", f"/api/revisoes/{revisao_id}/conclusao", token, json={"parecer": parecer})


def listar_usuarios(token):
    """Usuários para o filtro da Auditoria (GET /api/usuarios, só gestor/auditor). Devolve a lista."""
    if config.MODO_DEMO:
        return mock.listar_usuarios()
    pagina = _requisicao("GET", "/api/usuarios", token, params={"size": 100, "sort": "nome,asc"})
    return pagina.get("content", [])


def listar_predicoes(token, inicio=None, fim=None, usuario_id=None, faixa=None, pagina=0, tamanho=50):
    """Histórico paginado. Devolve uma página do Spring: {content: [...], totalElements, ...}.

    inicio e fim são datas (dias inteiros no horário de Brasília).
    """
    params = {
        "inicio": _instante(inicio) if inicio else None,
        "fim": _instante(fim, fim_do_dia=True) if fim else None,
        "usuarioId": usuario_id,
        "faixaRisco": faixa,
        "page": pagina,
        "size": tamanho,
        "sort": "criadoEm,desc",
    }
    params = {k: v for k, v in params.items() if v is not None}
    if config.MODO_DEMO:
        pagina_api = mock.listar_predicoes(params)
    else:
        pagina_api = _requisicao("GET", "/api/predicoes", token, params=params)
    for predicao in pagina_api.get("content", []):
        _completar(predicao)
    return pagina_api
