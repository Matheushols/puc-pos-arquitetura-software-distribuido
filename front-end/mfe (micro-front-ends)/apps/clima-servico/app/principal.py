from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from typing import Annotated

import httpx
from fastapi import Depends, FastAPI, Query, Request
from fastapi.responses import JSONResponse

from app.cache import CacheComValidade
from app.modelos import Previsao
from app.open_meteo import CidadeNaoEncontrada, OrigemIndisponivel, geocodificar, prever

TEMPO_LIMITE_SEGUNDOS = 8.0
CIDADE_PADRAO = "Belo Horizonte"

# Open-Meteo refreshes current conditions every 15 minutes.
cache_de_previsoes: CacheComValidade[Previsao] = CacheComValidade(duracao_segundos=600)


@asynccontextmanager
async def ciclo_de_vida(aplicacao: FastAPI) -> AsyncIterator[None]:
    async with httpx.AsyncClient(timeout=TEMPO_LIMITE_SEGUNDOS) as cliente:
        aplicacao.state.cliente = cliente
        yield


aplicacao = FastAPI(title="clima-servico", lifespan=ciclo_de_vida, docs_url=None, redoc_url=None)


def obter_cliente(requisicao: Request) -> httpx.AsyncClient:
    return requisicao.app.state.cliente


@aplicacao.exception_handler(OrigemIndisponivel)
async def tratar_origem_indisponivel(_: Request, erro: OrigemIndisponivel) -> JSONResponse:
    return JSONResponse({"erro": str(erro)}, status_code=504 if erro.esgotou_tempo else 502)


@aplicacao.exception_handler(CidadeNaoEncontrada)
async def tratar_cidade_nao_encontrada(_: Request, erro: CidadeNaoEncontrada) -> JSONResponse:
    return JSONResponse({"erro": f"cidade nao encontrada: {erro}"}, status_code=404)


@aplicacao.get("/saude")
async def saude() -> dict[str, str]:
    return {"situacao": "ok"}


@aplicacao.get("/api/clima", response_model=Previsao, response_model_by_alias=True)
async def clima(
    cliente: Annotated[httpx.AsyncClient, Depends(obter_cliente)],
    cidade: Annotated[
        str, Query(min_length=2, max_length=80, pattern=r"^[^\d<>{}\[\]]+$")
    ] = CIDADE_PADRAO,
) -> Previsao:
    nome = cidade.strip()
    chave = nome.casefold()

    em_cache = cache_de_previsoes.ler(chave)
    if em_cache is not None:
        return em_cache

    localidade = await geocodificar(cliente, nome)
    previsao = await prever(cliente, localidade)
    cache_de_previsoes.guardar(chave, previsao)
    return previsao
