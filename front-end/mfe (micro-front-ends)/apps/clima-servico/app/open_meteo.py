import httpx

from app.condicoes import traduzir_condicao
from app.modelos import CondicaoAtual, ExtremosDoDia, Localidade, Previsao

ENDERECO_DA_GEOCODIFICACAO = "https://geocoding-api.open-meteo.com/v1/search"
ENDERECO_DA_PREVISAO = "https://api.open-meteo.com/v1/forecast"


class OrigemIndisponivel(Exception):
    def __init__(self, mensagem: str, esgotou_tempo: bool = False) -> None:
        super().__init__(mensagem)
        self.esgotou_tempo = esgotou_tempo


class CidadeNaoEncontrada(Exception):
    pass


async def _pedir(cliente: httpx.AsyncClient, endereco: str, parametros: dict) -> dict:
    try:
        resposta = await cliente.get(endereco, params=parametros)
    except httpx.TimeoutException as erro:
        raise OrigemIndisponivel("o Open-Meteo nao respondeu", esgotou_tempo=True) from erro
    except httpx.HTTPError as erro:
        raise OrigemIndisponivel("falha de rede ao chamar o Open-Meteo") from erro

    if resposta.is_error:
        raise OrigemIndisponivel(f"o Open-Meteo respondeu {resposta.status_code}")
    return resposta.json()


async def geocodificar(cliente: httpx.AsyncClient, cidade: str) -> Localidade:
    dados = await _pedir(
        cliente,
        ENDERECO_DA_GEOCODIFICACAO,
        {"name": cidade, "language": "pt", "count": 1, "format": "json"},
    )
    resultados = dados.get("results") or []
    if not resultados:
        raise CidadeNaoEncontrada(cidade)

    lugar = resultados[0]
    return Localidade(
        nome=lugar["name"],
        estado=lugar.get("admin1"),
        pais=lugar.get("country"),
        latitude=lugar["latitude"],
        longitude=lugar["longitude"],
    )


async def prever(cliente: httpx.AsyncClient, localidade: Localidade) -> Previsao:
    dados = await _pedir(
        cliente,
        ENDERECO_DA_PREVISAO,
        {
            "latitude": localidade.latitude,
            "longitude": localidade.longitude,
            "current": "temperature_2m,apparent_temperature,relative_humidity_2m,"
            "wind_speed_10m,weather_code,is_day",
            "daily": "temperature_2m_max,temperature_2m_min",
            # Units are pinned here so the front never has to guess or convert them.
            "temperature_unit": "celsius",
            "wind_speed_unit": "kmh",
            "timezone": "auto",
            "forecast_days": 1,
        },
    )
    atual = dados["current"]
    diario = dados["daily"]

    return Previsao(
        localidade=localidade,
        atual=CondicaoAtual(
            temperatura=round(atual["temperature_2m"]),
            sensacao_termica=round(atual["apparent_temperature"]),
            umidade=round(atual["relative_humidity_2m"]),
            vento_km_h=round(atual["wind_speed_10m"]),
            codigo=atual["weather_code"],
            condicao=traduzir_condicao(atual["weather_code"]),
            eh_dia=bool(atual["is_day"]),
        ),
        hoje=ExtremosDoDia(
            maxima=round(diario["temperature_2m_max"][0]),
            minima=round(diario["temperature_2m_min"][0]),
        ),
        medido_em=atual["time"],
    )
