"""PostgreSQL in a container with the same image as the docker-compose.yml (section 20.1), and tokens signed with a
test key instead of Keycloak's."""
import copy
import json
import os
import time
import uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa

CONTRATOS = Path(__file__).resolve().parents[2] / "contratos" / "eventos"
CHAVE = rsa.generate_private_key(public_exponent=65537, key_size=2048)
EMISSOR = "http://localhost:8180/realms/trilha"


@pytest.fixture(scope="session")
def banco():
    from testcontainers.postgres import PostgresContainer

    with PostgresContainer("postgres:16-alpine", username="svc_certificados", password="trilha-teste",
                           dbname="trilha_certificados", driver="psycopg") as postgres:
        os.environ["DATABASE_URL"] = postgres.get_connection_url()
        os.environ["PROCESSOS_EM_SEGUNDO_PLANO"] = "false"
        yield postgres.get_connection_url()


@pytest.fixture(scope="session")
def sessoes(banco):
    from app.banco import criar_engine, fabrica_de_sessoes, migrar

    engine = criar_engine(banco)
    migrar(engine)
    yield fabrica_de_sessoes(engine)
    engine.dispose()


@pytest.fixture(scope="session")
def cliente(banco, sessoes):
    from fastapi.testclient import TestClient

    from app import seguranca
    from app.api import app

    seguranca.chave_de_assinatura = lambda token: CHAVE.public_key()
    with TestClient(app, raise_server_exceptions=False) as cliente:
        yield cliente


def token(aluno_id: str, perfis=("aluno",), emissor: str = EMISSOR) -> str:
    agora = datetime.now(timezone.utc)
    return jwt.encode({"sub": aluno_id, "iss": emissor, "aud": "trilha-api", "iat": agora,
                       "exp": agora + timedelta(minutes=5), "realm_access": {"roles": list(perfis)}},
                      CHAVE, algorithm="RS256")


def exemplo(tipo: str) -> dict:
    return json.loads((CONTRATOS / "exemplos" / f"{tipo}.json").read_text(encoding="utf-8"))


def conclusao(aluno_id: str | None = None, curso_id: str | None = None, duracao: int = 33600) -> dict:
    """The CursoConcluido of the contract, for a new student so tests do not see each other."""
    envelope = copy.deepcopy(exemplo("CursoConcluido"))
    envelope["eventoId"] = str(uuid.uuid4())
    envelope["dados"]["alunoId"] = aluno_id or str(uuid.uuid4())
    envelope["dados"]["cursoId"] = curso_id or f"curso-{time.time_ns()}"
    envelope["dados"]["duracaoTotalSegundos"] = duracao
    return envelope
