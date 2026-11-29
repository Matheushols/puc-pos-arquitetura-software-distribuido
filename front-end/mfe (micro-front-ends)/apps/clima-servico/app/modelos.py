from pydantic import BaseModel, ConfigDict
from pydantic.alias_generators import to_camel


class ModeloDoDominio(BaseModel):
    # The front reads camelCase JSON, like the other two slices' services.
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class Localidade(ModeloDoDominio):
    nome: str
    estado: str | None
    pais: str | None
    latitude: float
    longitude: float


class CondicaoAtual(ModeloDoDominio):
    temperatura: int
    sensacao_termica: int
    umidade: int
    vento_km_h: int
    codigo: int
    condicao: str
    eh_dia: bool


class ExtremosDoDia(ModeloDoDominio):
    maxima: int
    minima: int


class Previsao(ModeloDoDominio):
    localidade: Localidade
    atual: CondicaoAtual
    hoje: ExtremosDoDia
    medido_em: str
