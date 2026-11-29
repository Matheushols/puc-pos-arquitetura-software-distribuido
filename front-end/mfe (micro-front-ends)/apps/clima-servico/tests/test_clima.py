import httpx
import pytest
from fastapi.testclient import TestClient

from app.principal import aplicacao, cache_de_previsoes, obter_cliente

GEOCODIFICACAO = {
    "results": [
        {
            "name": "Belo Horizonte",
            "admin1": "Minas Gerais",
            "country": "Brasil",
            "latitude": -19.92,
            "longitude": -43.94,
        }
    ]
}

PREVISAO = {
    "current": {
        "time": "2026-11-28T23:00",
        "temperature_2m": 21.4,
        "apparent_temperature": 24.1,
        "relative_humidity_2m": 88,
        "wind_speed_10m": 4.6,
        "weather_code": 2,
        "is_day": 0,
    },
    "daily": {"temperature_2m_max": [27.6], "temperature_2m_min": [17.2]},
}


def cliente_falso(tratar) -> TestClient:
    transporte = httpx.MockTransport(tratar)

    async def cliente_de_teste():
        async with httpx.AsyncClient(transport=transporte) as cliente:
            yield cliente

    aplicacao.dependency_overrides[obter_cliente] = cliente_de_teste
    return TestClient(aplicacao)


def responder_normalmente(requisicao: httpx.Request) -> httpx.Response:
    if "geocoding" in requisicao.url.host:
        return httpx.Response(200, json=GEOCODIFICACAO)
    return httpx.Response(200, json=PREVISAO)


@pytest.fixture(autouse=True)
def limpar_estado():
    cache_de_previsoes.limpar()
    yield
    aplicacao.dependency_overrides.clear()


def test_traduz_condicao_e_arredonda_unidades():
    corpo = cliente_falso(responder_normalmente).get("/api/clima?cidade=Belo Horizonte").json()

    assert corpo["localidade"]["nome"] == "Belo Horizonte"
    assert corpo["atual"]["temperatura"] == 21
    assert corpo["atual"]["sensacaoTermica"] == 24
    assert corpo["atual"]["condicao"] == "parcialmente nublado"
    assert corpo["atual"]["ehDia"] is False
    assert corpo["hoje"] == {"maxima": 28, "minima": 17}


def test_pede_unidades_explicitas_a_origem():
    pedidos: list[httpx.Request] = []

    def registrar(requisicao: httpx.Request) -> httpx.Response:
        pedidos.append(requisicao)
        return responder_normalmente(requisicao)

    cliente_falso(registrar).get("/api/clima")

    previsao = next(pedido for pedido in pedidos if "forecast" in pedido.url.path)
    assert previsao.url.params["temperature_unit"] == "celsius"
    assert previsao.url.params["wind_speed_unit"] == "kmh"


def test_cidade_inexistente_vira_404():
    def sem_resultado(requisicao: httpx.Request) -> httpx.Response:
        return httpx.Response(200, json={})

    resposta = cliente_falso(sem_resultado).get("/api/clima?cidade=Lugar Nenhum")
    assert resposta.status_code == 404


@pytest.mark.parametrize("cidade", ["a", "<script>", "x" * 81, "123"])
def test_recusa_parametro_invalido(cidade: str):
    resposta = cliente_falso(responder_normalmente).get("/api/clima", params={"cidade": cidade})
    assert resposta.status_code == 422


def test_origem_lenta_vira_504():
    def lenta(requisicao: httpx.Request) -> httpx.Response:
        raise httpx.ReadTimeout("lenta", request=requisicao)

    assert cliente_falso(lenta).get("/api/clima").status_code == 504


def test_origem_com_erro_vira_502():
    def quebrada(requisicao: httpx.Request) -> httpx.Response:
        return httpx.Response(500)

    resposta = cliente_falso(quebrada).get("/api/clima")
    assert resposta.status_code == 502
    assert resposta.json() == {"erro": "o Open-Meteo respondeu 500"}


def test_expoe_rota_de_saude():
    assert TestClient(aplicacao).get("/saude").json() == {"situacao": "ok"}
