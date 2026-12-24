"""Runs the Soda rules for a month and records the results, which decide whether the payment can be closed."""

import os
import re
import sys
from pathlib import Path

import psycopg2
from ruamel.yaml import YAML
from soda.scan import Scan

PASTA = Path(__file__).parent
FONTES = ("operacional", "analitico")
SITUACOES = {"pass": "APROVADA", "warn": "ALERTA", "fail": "REPROVADA"}


def executar_regras(fonte: str, mes: str) -> dict[str, dict]:
    scan = Scan()
    scan.set_data_source_name(fonte)
    scan.set_scan_definition_name(f"ordenha-{fonte}")
    scan.add_configuration_yaml_file(str(PASTA / "configuracao.yml"))
    scan.add_sodacl_yaml_file(str(PASTA / "regras" / f"{fonte}.yml"))
    scan.add_variables({"MES": mes})
    scan.execute()
    if scan.has_error_logs():
        print(scan.get_error_logs_text(), file=sys.stderr)
    return {c["name"]: c for c in scan.get_scan_results()["checks"]}


def avaliar(responsaveis: list[dict], checks: dict[str, dict]) -> list[dict]:
    """A rule that did not run is an error, never an approval."""
    sem_responsavel = checks.keys() - {r["regra"] for r in responsaveis}
    if sem_responsavel:
        raise SystemExit(f"Regras sem dono em responsaveis.yml: {', '.join(sorted(sem_responsavel))}")
    resultados = []
    for regra in responsaveis:
        check = checks.get(regra["regra"], {})
        situacao = SITUACOES.get(check.get("outcome"), "ERRO")
        valor = (check.get("diagnostics") or {}).get("value")
        resultados.append({"produtores": None, **regra, "situacao": situacao, "valor": valor})
    return resultados


def gravar(cursor, mes: str, iniciada_em, resultados: list[dict]) -> None:
    cursor.execute(
        "insert into qualidade.execucao (mes, iniciada_em) values (%s, %s) returning id", (mes, iniciada_em)
    )
    execucao = cursor.fetchone()[0]
    for r in resultados:
        cursor.execute(
            """insert into qualidade.resultado
               (execucao_id, regra, dimensao, tabela, dono, critica, escopo, situacao, valor)
               values (%(execucao)s, %(regra)s, %(dimensao)s, %(tabela)s, %(dono)s, %(critica)s, %(escopo)s,
                       %(situacao)s, %(valor)s)""",
            {**r, "execucao": execucao},
        )
        if r["critica"] and r["escopo"] == "PRODUTOR" and r["situacao"] == "REPROVADA":
            cursor.execute(
                f"""insert into qualidade.produtor_reprovado (execucao_id, regra, produtor_id)
                    select %(execucao)s, %(regra)s, produtor_id from ({r["produtores"]}) p""",
                {"execucao": execucao, "regra": r["regra"], "mes": mes},
            )


def main() -> int:
    mes = sys.argv[1] if len(sys.argv) > 1 else os.environ["MES_REFERENCIA"]
    if not re.fullmatch(r"\d{4}-(0[1-9]|1[0-2])", mes):
        raise SystemExit("Uso: soda [AAAA-MM]")
    responsaveis = YAML(typ="safe").load((PASTA / "regras" / "responsaveis.yml").read_text(encoding="utf-8"))
    conexao = psycopg2.connect(
        host=os.environ["SODA_HOST"],
        dbname="ordenha",
        user=os.environ["SODA_USER"],
        password=os.environ["SODA_PASSWORD"],
    )
    with conexao, conexao.cursor() as cursor:
        # The start comes from the database clock: the closing compares it with the time of the last dbt run.
        cursor.execute("select clock_timestamp()")
        iniciada_em = cursor.fetchone()[0]
    checks: dict[str, dict] = {}
    for fonte in FONTES:
        checks |= executar_regras(fonte, mes)
    resultados = avaliar(responsaveis, checks)
    with conexao, conexao.cursor() as cursor:
        gravar(cursor, mes, iniciada_em, resultados)
    conexao.close()

    print(f"\nRegras de {mes}:")
    for r in resultados:
        print(f"  {r['situacao']:<9} {'crítica' if r['critica'] else '':<8} {r['regra']}")
    return 1 if any(r["critica"] and r["situacao"] in ("REPROVADA", "ERRO") for r in resultados) else 0


if __name__ == "__main__":
    sys.exit(main())
