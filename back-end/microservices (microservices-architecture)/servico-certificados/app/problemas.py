"""Problem Details (RFC 9457) for every error, as in the Java services (section 18, T22)."""
import logging

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException

LOG = logging.getLogger(__name__)
TIPO = "application/problem+json"
TITULOS = {400: "Requisição inválida", 401: "Não autenticado", 403: "Acesso negado", 404: "Não encontrado",
           405: "Método não permitido", 409: "Conflito", 422: "Regra de negócio violada", 500: "Erro interno",
           503: "Serviço indisponível"}


def problema(request: Request, status: int, detalhe: str, **extras) -> JSONResponse:
    corpo = {"type": "about:blank", "title": TITULOS.get(status, "Erro"), "status": status, "detail": detalhe,
             "instance": request.url.path, **extras}
    return JSONResponse(corpo, status_code=status, media_type=TIPO)


def registrar(app: FastAPI) -> None:
    @app.exception_handler(StarletteHTTPException)
    async def http(request: Request, erro: StarletteHTTPException):
        resposta = problema(request, erro.status_code, str(erro.detail))
        if erro.status_code == 401:
            resposta.headers["WWW-Authenticate"] = "Bearer"
        return resposta

    @app.exception_handler(RequestValidationError)
    async def validacao(request: Request, erro: RequestValidationError):
        campos = [{"campo": ".".join(str(p) for p in e["loc"]), "mensagem": e["msg"]} for e in erro.errors()]
        return problema(request, 400, "Dados inválidos.", erros=campos)

    @app.exception_handler(Exception)
    async def inesperado(request: Request, erro: Exception):
        LOG.exception("Erro não tratado em %s", request.url.path)
        return problema(request, 500, "Não foi possível concluir a operação.")
