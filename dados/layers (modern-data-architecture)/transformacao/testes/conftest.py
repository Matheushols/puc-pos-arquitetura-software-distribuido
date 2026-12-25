"""Runs the real dbt project over a DuckLake in local files, without the containers."""

import itertools
import json
import os
import shutil
import subprocess
from datetime import datetime, timedelta, timezone

import duckdb
import pytest

PROJETO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RECIFE = timezone(timedelta(hours=-3))


def hora(texto):
    return datetime.fromisoformat(texto).replace(tzinfo=RECIFE)


class Lago:
    def __init__(self, pasta):
        self.pasta = pasta
        os.makedirs(pasta)
        self.catalogo = f"{pasta}/dados.ducklake"
        self.ids = itertools.count()
        with self.abrir() as c:
            c.execute("CREATE SCHEMA bronze")
            c.execute(
                "CREATE TABLE bronze.eventos_brutos"
                " (evento_id VARCHAR, topico VARCHAR, payload JSON, recebido_em TIMESTAMPTZ, lote_id VARCHAR)"
            )

    def abrir(self):
        c = duckdb.connect(config={"extension_directory": os.environ["DUCKDB_EXTENSOES"]})
        c.execute("LOAD ducklake; SET TimeZone = 'America/Recife'")
        c.execute(f"ATTACH 'ducklake:{self.catalogo}' AS lago (DATA_PATH '{self.pasta}/dados/', DATA_INLINING_ROW_LIMIT 0)")
        c.execute("USE lago")
        return c

    def sql(self, consulta):
        with self.abrir() as c:
            return c.execute(consulta).fetchall()

    def um(self, consulta):
        return self.sql(consulta)[0][0]

    def receber(self, eventos):
        """Writes a microbatch in the bronze layer, as the ingestion does. An event is (topic, fields, received at)."""
        arquivo = f"{self.pasta}/lote-{next(self.ids)}.json"
        with open(arquivo, "w", encoding="utf-8") as f:
            for topico, campos, recebido in eventos:
                linha = {"evento_id": campos.get("evento_id"), "topico": topico, "payload": campos, "recebido_em": recebido.isoformat()}
                f.write(json.dumps(linha) + "\n")
        self.sql(
            "INSERT INTO bronze.eventos_brutos SELECT evento_id, topico, payload, recebido_em, 'teste'"
            f" FROM read_json('{arquivo}', columns={{evento_id: 'VARCHAR', topico: 'VARCHAR', payload: 'JSON', recebido_em: 'TIMESTAMPTZ'}})"
        )

    def evento(self, grupo, origem, tipo, quando, recebido=None, **campos):
        campos = {"evento_id": f"e{next(self.ids)}", "ocorrido_em": quando.isoformat(), **campos}
        return (f"pedal/{grupo}/{origem}/{tipo}", campos, recebido or quando + timedelta(seconds=5))

    def viagem(self, viagem, inicio, minutos=None, origem="derby-1", destino="derby-2", plano="avulso", movimento_ate=None, recebido=None):
        """The events of a trip. Without "minutos" there is no return, and the bicycle stops after "movimento_ate" minutes."""
        eventos = [
            self.evento("estacoes", origem, "retirada", inicio, recebido, viagem_id=viagem, bicicleta_id="B0001"),
            self.evento("app", "app", "viagem", inicio, recebido, viagem_id=viagem, usuario_pseudonimo=f"u-{viagem}", plano=plano),
        ]
        if minutos is not None:
            fim = inicio + timedelta(minutes=minutos)
            eventos.append(self.evento("estacoes", destino, "devolucao", fim, recebido, viagem_id=viagem, bicicleta_id="B0001"))
        for minuto in range(0, movimento_ate + 6, 2) if movimento_ate else []:
            passo = min(minuto, movimento_ate)
            eventos.append(self.gps(viagem, inicio + timedelta(minutes=minuto), -8.05, -34.95 + 0.0005 * passo, recebido))
        return eventos

    def gps(self, viagem, quando, latitude, longitude, recebido=None):
        return self.evento("bicicletas", "B0001", "gps", quando, recebido, viagem_id=viagem, latitude=latitude, longitude=longitude)

    def dbt(self, *argumentos, agora, falha=False):
        ambiente = {
            **os.environ,
            "LAGO_CATALOGO": self.catalogo,
            "LAGO_DADOS": f"{self.pasta}/dados/",
            "ENTREGAS": f"{self.pasta}/",
            "PEDAL_AGORA": agora.isoformat(),
            "DBT_TARGET_PATH": f"{os.path.dirname(self.pasta)}/saida",
            "DBT_LOG_PATH": f"{os.path.dirname(self.pasta)}/logs",
            "DBT_PROFILES_DIR": PROJETO,
        }
        r = subprocess.run(["/usr/local/bin/dbt", *argumentos], cwd=PROJETO, env=ambiente, capture_output=True, text=True)
        assert (r.returncode != 0) == falha, r.stdout + r.stderr
        return r.stdout

    def operacional(self, agora, *mais, **opcoes):
        return self.dbt("build", "--select", "tag:operacional", *mais, agora=agora, **opcoes)

    def noturno(self, agora):
        return self.dbt("build", "--select", "tag:noturno", "--vars", '{"atrasados": true}', agora=agora)


@pytest.fixture(scope="session")
def semeado(tmp_path_factory):
    """A lake with only the stations and bicycles. DuckLake records the path of the data, so every test uses the same folder."""
    pasta = tmp_path_factory.mktemp("lago")
    lago = Lago(str(pasta / "atual"))
    lago.dbt("seed", agora=hora("2027-05-10T07:00:00"))
    shutil.copytree(lago.pasta, pasta / "modelo")
    return lago


@pytest.fixture
def lago(semeado):
    shutil.rmtree(semeado.pasta)
    shutil.copytree(f"{os.path.dirname(semeado.pasta)}/modelo", semeado.pasta)
    return semeado
