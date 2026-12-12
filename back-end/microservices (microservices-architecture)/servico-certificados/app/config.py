"""Settings read from the environment, the same names the docker-compose.yml uses."""
import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Config:
    database_url: str
    kafka_bootstrap: str
    jwt_issuer: str
    jwk_set_uri: str
    jwt_audience: str
    intervalo_do_relay: float
    tentativas: int
    processos_em_segundo_plano: bool


def carregar() -> Config:
    return Config(
        database_url=os.getenv(
            "DATABASE_URL", "postgresql+psycopg://svc_certificados:troque-esta-senha@localhost:5432/trilha_certificados"),
        kafka_bootstrap=os.getenv("KAFKA_BOOTSTRAP", "localhost:9094"),
        jwt_issuer=os.getenv("JWT_ISSUER", "http://localhost:8180/realms/trilha"),
        jwk_set_uri=os.getenv("JWK_SET_URI", "http://localhost:8180/realms/trilha/protocol/openid-connect/certs"),
        jwt_audience=os.getenv("JWT_AUDIENCE", "trilha-api"),
        intervalo_do_relay=float(os.getenv("RELAY_INTERVALO_S", "0.2")),
        tentativas=int(os.getenv("CONSUMIDOR_TENTATIVAS", "3")),
        processos_em_segundo_plano=os.getenv("PROCESSOS_EM_SEGUNDO_PLANO", "true").lower() == "true",
    )
