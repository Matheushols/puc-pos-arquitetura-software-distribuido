"""Engine, sessions and a small migration runner in the spirit of Flyway: numbered SQL files, applied once."""
import re
from contextlib import contextmanager
from importlib import resources
from typing import Iterator

from sqlalchemy import create_engine, text
from sqlalchemy.engine import Engine
from sqlalchemy.orm import Session, sessionmaker


def criar_engine(url: str) -> Engine:
    return create_engine(url, pool_pre_ping=True, pool_size=5, max_overflow=5)


def fabrica_de_sessoes(engine: Engine) -> sessionmaker[Session]:
    return sessionmaker(bind=engine, expire_on_commit=False)


@contextmanager
def transacao(sessoes: sessionmaker[Session]) -> Iterator[Session]:
    sessao = sessoes()
    try:
        yield sessao
        sessao.commit()
    except Exception:
        sessao.rollback()
        raise
    finally:
        sessao.close()


def migrar(engine: Engine) -> list[str]:
    """Applies the pending files of app/migracoes in version order, under an advisory lock (many replicas)."""
    arquivos = sorted(
        (f for f in resources.files("app.migracoes").iterdir() if f.name.endswith(".sql")),
        key=lambda f: int(re.match(r"V(\d+)__", f.name).group(1)),
    )
    aplicadas = []
    with engine.begin() as conexao:
        conexao.execute(text("SELECT pg_advisory_xact_lock(20261212)"))
        conexao.execute(text(
            "CREATE TABLE IF NOT EXISTS schema_versao (versao INT PRIMARY KEY, arquivo VARCHAR(200) NOT NULL, "
            "aplicada_em TIMESTAMPTZ NOT NULL DEFAULT now())"))
        feitas = {linha[0] for linha in conexao.execute(text("SELECT versao FROM schema_versao"))}
        for arquivo in arquivos:
            versao = int(re.match(r"V(\d+)__", arquivo.name).group(1))
            if versao in feitas:
                continue
            conexao.exec_driver_sql(arquivo.read_text(encoding="utf-8"))
            conexao.execute(text("INSERT INTO schema_versao (versao, arquivo) VALUES (:v, :a)"),
                            {"v": versao, "a": arquivo.name})
            aplicadas.append(arquivo.name)
    return aplicadas
