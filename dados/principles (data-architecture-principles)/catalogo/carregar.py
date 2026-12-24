"""Loads the catalog: structure, dbt lineage, glossary, owners, classifications and the results of the Soda rules.

It can run again at any time. What already exists is updated.
"""

import base64
import os
import re
import subprocess
import sys
import unicodedata
from pathlib import Path

import psycopg2
import requests
import yaml

PASTA = Path(__file__).parent
API = os.environ["OPENMETADATA_URL"] + "/v1"
PREFIXO = "ordenha.ordenha."  # service and database
GLOSSARIO = "Ordenha"
CLASSIFICACAO = "OrdenhaAcesso"
DEFINICAO_SODA = "regraDoSoda"
CONFLITO = 409
SITUACOES = {"APROVADA": "Success", "ALERTA": "Failed", "REPROVADA": "Failed", "ERRO": "Aborted"}

sessao = requests.Session()


def chamar(metodo: str, caminho: str, corpo=None, aceitar=(), **opcoes):
    resposta = sessao.request(metodo, API + caminho, json=corpo, timeout=60, **opcoes)
    if not resposta.ok and resposta.status_code not in aceitar:
        raise SystemExit(f"{metodo} {caminho} respondeu {resposta.status_code}: {resposta.text[:500]}")
    return resposta.json() if resposta.content else None


def identificador(texto: str) -> str:
    sem_acento = unicodedata.normalize("NFKD", texto).encode("ascii", "ignore").decode()
    return re.sub(r"[^A-Za-z0-9]+", "-", sem_acento).strip("-").lower()


def entrar() -> str:
    """Signs in as administrator only to get the token of the ingestion bot, which everything else uses."""
    senha = base64.b64encode(os.environ["OM_ADMIN_SENHA"].encode()).decode()
    login = chamar("POST", "/users/login", {"email": os.environ["OM_ADMIN_EMAIL"], "password": senha})
    sessao.headers["Authorization"] = f"Bearer {login['accessToken']}"
    robo = chamar("GET", "/bots/name/ingestion-bot")["botUser"]["id"]
    return chamar("GET", f"/users/auth-mechanism/{robo}")["config"]["JWTToken"]


def ingerir(arquivo: str, token: str) -> None:
    print(f"ingestão: {arquivo}", flush=True)
    comando = [sys.executable, "-m", "metadata", "ingest", "-c", str(PASTA / "ingestao" / arquivo)]
    subprocess.run(comando, env={**os.environ, "OM_TOKEN": token}, check=True)


def criar_donos(nomes: list[str]) -> dict[str, dict]:
    donos = {}
    for nome in nomes:
        time = chamar("PUT", "/teams", {"name": identificador(nome), "displayName": nome, "teamType": "Group"})
        donos[nome] = {"id": time["id"], "type": "team"}
    return donos


def criar_classificacoes(classificacoes: dict[str, str]) -> None:
    descricao = "Quem pode ver cada dado (seção 14.2)."
    chamar("PUT", "/classifications", {"name": CLASSIFICACAO, "description": descricao, "mutuallyExclusive": True})
    for nome, quem_ve in classificacoes.items():
        chamar("PUT", "/tags", {"name": nome, "description": quem_ve, "classification": CLASSIFICACAO})


def criar_termos(termos: list[dict], donos: dict[str, dict]) -> dict[str, list[dict]]:
    """Returns the glossary labels of each column."""
    descricao = "Definições oficiais da cooperativa. Cada termo tem um dono."
    chamar("PUT", "/glossaries", {"name": GLOSSARIO, "displayName": "Glossário da Ordenha", "description": descricao})
    por_coluna: dict[str, list[dict]] = {}
    for termo in termos:
        criado = chamar("PUT", "/glossaryTerms", {
            "glossary": GLOSSARIO,
            "name": identificador(termo["nome"]),
            "displayName": termo["nome"],
            "description": termo["definicao"],
            "owners": [donos[termo["dono"]]],
        })
        for coluna in termo["colunas"]:
            por_coluna.setdefault(coluna, []).append(etiqueta(criado["fullyQualifiedName"], "Glossary"))
    return por_coluna


def etiqueta(nome: str, origem: str) -> dict:
    return {"tagFQN": nome, "source": origem, "labelType": "Manual", "state": "Confirmed"}


def classificada(nome: str) -> dict:
    return etiqueta(f"{CLASSIFICACAO}.{nome}", "Classification")


def descrever_tabela(nome: str, dados: dict, donos: dict[str, dict], termos: dict[str, list[dict]]) -> None:
    tabela = chamar("GET", f"/tables/name/{PREFIXO}{nome}?fields=owners,tags,columns")
    alteracoes = [
        {"op": "add", "path": "/owners", "value": [donos[dados["dono"]]]},
        {"op": "add", "path": "/tags", "value": [classificada(dados["classificacao"])]},
    ]
    if "descricao" in dados:
        alteracoes.append({"op": "add", "path": "/description", "value": dados["descricao"]})
    colunas = {c["name"]: i for i, c in enumerate(tabela["columns"])}
    etiquetas = {c: termos.pop(f"{nome}.{c}", []) for c in colunas}
    for coluna, classificacao in dados.get("colunas", {}).items():
        etiquetas[coluna] = etiquetas[coluna] + [classificada(classificacao)]
    for coluna, lista in etiquetas.items():
        if lista:
            alteracoes.append({"op": "add", "path": f"/columns/{colunas[coluna]}/tags", "value": lista})
    chamar("PATCH", f"/tables/{tabela['id']}", alteracoes, headers={"Content-Type": "application/json-patch+json"})


def ultimos_resultados() -> list[tuple]:
    conexao = psycopg2.connect(
        host="postgres", dbname="ordenha", user="catalogo", password=os.environ["CATALOGO_DB_PASSWORD"]
    )
    with conexao, conexao.cursor() as cursor:
        cursor.execute(
            """select r.tabela, r.regra, r.dimensao, r.dono, r.critica, r.situacao, r.valor, e.mes,
                      (extract(epoch from e.terminada_em) * 1000)::bigint
               from qualidade.resultado r join qualidade.execucao e on e.id = r.execucao_id
               where e.id = (select max(id) from qualidade.execucao)"""
        )
        return cursor.fetchall()


def publicar_regras(donos: dict[str, dict]) -> int:
    chamar("PUT", "/dataQuality/testDefinitions", {
        "name": DEFINICAO_SODA,
        "displayName": "Regra do Soda",
        "description": "Regra declarada em qualidade/soda/regras.",
        "entityType": "TABLE",
        "testPlatforms": ["Soda"],
    })
    resultados = ultimos_resultados()
    for tabela in {r[0] for r in resultados}:
        nome = PREFIXO + tabela
        if sessao.get(f"{API}/dataQuality/testSuites/name/{nome}.testSuite", timeout=60).status_code == 404:
            corpo = {"name": f"{nome}.testSuite", "executableEntityReference": nome}
            chamar("POST", "/dataQuality/testSuites/executable", corpo)
    for tabela, regra, dimensao, dono, critica, situacao, valor, mes, quando in resultados:
        nome = PREFIXO + tabela
        caso = chamar("PUT", "/dataQuality/testCases", {
            "name": identificador(regra),
            "displayName": regra,
            "description": f"Dimensão: {dimensao}. {'Crítica: bloqueia o pagamento.' if critica else 'Gera alerta.'}",
            "testDefinition": DEFINICAO_SODA,
            "entityLink": f"<#E::table::{nome}>",
            "testSuite": f"{nome}.testSuite",
            "owners": [donos[dono]],
        })
        chamar("PUT", f"/dataQuality/testCases/{caso['fullyQualifiedName']}/testCaseResult", {
            "timestamp": quando,
            "testCaseStatus": SITUACOES[situacao],
            "result": f"{situacao} em {mes}" + ("" if valor is None else f" (valor: {valor.normalize():f})"),
        }, aceitar=(CONFLITO,))  # the result of this execution is already there
    return len(resultados)


def entregar_token(token: str) -> None:
    """pagamento registers its lineage with this token. It comes last, when the tables are already in the catalog."""
    arquivo = os.environ.get("TOKEN_ARQUIVO")
    if arquivo:
        Path(arquivo).write_text(token)
        os.chmod(arquivo, 0o444)


def main() -> None:
    if not Path("/dbt/target/run_results.json").exists():
        raise SystemExit("Rode o dbt antes de carregar o catálogo: a linhagem vem do manifesto dele.")
    token = entrar()
    sessao.headers["Authorization"] = f"Bearer {token}"
    ingerir("postgres.yaml", token)
    ingerir("dbt.yaml", token)

    dados = yaml.safe_load((PASTA / "glossario.yaml").read_text(encoding="utf-8"))
    donos = criar_donos(dados["donos"])
    criar_classificacoes(dados["classificacoes"])
    termos = criar_termos(dados["termos"], donos)
    for nome, tabela in dados["tabelas"].items():
        descrever_tabela(nome, tabela, donos, termos)
    if termos:
        raise SystemExit(f"Colunas do glossário que não existem: {', '.join(termos)}")
    regras = publicar_regras(donos)
    entregar_token(token)
    print(f"Catálogo carregado: {len(dados['tabelas'])} tabelas, {len(dados['termos'])} termos, {regras} regras.")


if __name__ == "__main__":
    main()
