#!/usr/bin/env python3
"""Load test of the Volta stack through the entry API. Only the standard library, so it runs anywhere.

Scenarios, all with the same concurrency:
  1. cadastro      POST /usuarios                      (one user per purchase, so no fraud rule fires)
  2. webhook       COMPRA_FEITA signed with HMAC       (time until the store gets its answer)
  3. ponta a ponta COMPRA_FEITA -> pending cashback in the balance, CONFIRMADA -> available cashback
  4. saldo         GET /usuarios/{id}/saldo            (read path)
At the end it saves one JSON file with every percentile and `docker stats` of the containers.

    python scripts/desempenho.py --rotulo kafka-redis --compras 300 --concorrencia 20

The entry API must be started with high limits, otherwise the run measures the 429 answers:
    LIMITE_POR_MINUTO=1000000 LIMITE_WEBHOOKS_POR_MINUTO=1000000 docker compose up -d
"""
import argparse
import hashlib
import hmac
import json
import statistics
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
import uuid
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

LOJA = "10000000-0000-4000-8000-000000000001"
SEGREDO_LOJA = b"segredo-passo-firme-local"
CHAVE = "chave-painel-local"


class Cliente:
    def __init__(self, base):
        self.base = base.rstrip("/")

    def chamar(self, metodo, caminho, corpo=None, cabecalhos=None):
        dados = corpo.encode() if isinstance(corpo, str) else corpo
        pedido = urllib.request.Request(self.base + caminho, data=dados, method=metodo)
        pedido.add_header("Content-Type", "application/json")
        for nome, valor in (cabecalhos or {}).items():
            pedido.add_header(nome, valor)
        inicio = time.perf_counter()
        try:
            with urllib.request.urlopen(pedido, timeout=60) as resposta:
                texto = resposta.read().decode()
                status = resposta.status
        except urllib.error.HTTPError as erro:
            texto = erro.read().decode()
            status = erro.code
        return status, texto, (time.perf_counter() - inicio) * 1000

    def com_chave(self, metodo, caminho, corpo=None):
        return self.chamar(metodo, caminho, corpo, {"X-Api-Key": CHAVE})

    def webhook(self, corpo):
        carimbo = str(int(time.time()))
        assinatura = hmac.new(SEGREDO_LOJA, f"{carimbo}.{corpo}".encode(), hashlib.sha256).hexdigest()
        return self.chamar("POST", f"/api/v1/lojas/{LOJA}/webhook", corpo,
                           {"X-Volta-Timestamp": carimbo, "X-Volta-Assinatura": "sha256=" + assinatura})


def resumo(amostras):
    if not amostras:
        return {"n": 0}
    ordenadas = sorted(amostras)

    def p(q):
        return round(ordenadas[min(len(ordenadas) - 1, int(q * len(ordenadas)))], 1)

    return {"n": len(ordenadas), "media": round(statistics.fmean(ordenadas), 1), "p50": p(0.50),
            "p95": p(0.95), "p99": p(0.99), "max": round(ordenadas[-1], 1)}


def em_paralelo(tarefas, concorrencia, funcao):
    inicio = time.perf_counter()
    with ThreadPoolExecutor(concorrencia) as executor:
        resultados = list(executor.map(funcao, tarefas))
    return resultados, time.perf_counter() - inicio


def aguardar(cliente, usuario, campo, prazo_s):
    """Polls the balance every 20 ms; returns the moment the field became positive, or None."""
    limite = time.perf_counter() + prazo_s
    while time.perf_counter() < limite:
        status, texto, _ = cliente.com_chave("GET", f"/api/v1/usuarios/{usuario}/saldo")
        if status == 200 and float(json.loads(texto)[campo]) > 0:
            return time.perf_counter()
        time.sleep(0.02)
    return None


def estatisticas_docker():
    try:
        saida = subprocess.run(["docker", "stats", "--no-stream", "--format", "{{json .}}"],
                               capture_output=True, text=True, timeout=60).stdout
    except (OSError, subprocess.SubprocessError):
        return []
    linhas = [json.loads(l) for l in saida.splitlines() if l.strip()]
    return [{"nome": l["Name"], "cpu": l["CPUPerc"], "memoria": l["MemUsage"].split(" / ")[0]}
            for l in linhas if l["Name"].startswith("volta-")]


def main():
    argumentos = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    argumentos.add_argument("--rotulo", required=True, help="nome da variante medida, vai no arquivo de saída")
    argumentos.add_argument("--url", default="http://localhost:8080")
    argumentos.add_argument("--compras", type=int, default=300)
    argumentos.add_argument("--concorrencia", type=int, default=20)
    argumentos.add_argument("--leituras", type=int, default=3000)
    argumentos.add_argument("--saida", default="docs/desempenho")
    opcoes = argumentos.parse_args()
    cliente = Cliente(opcoes.url)
    rodada = uuid.uuid4().hex[:8]
    resultado = {"rotulo": opcoes.rotulo, "compras": opcoes.compras, "concorrencia": opcoes.concorrencia,
                 "inicio": time.strftime("%Y-%m-%dT%H:%M:%S")}
    falhas = {"cadastro": 0, "webhook": 0, "pendente": 0, "disponivel": 0, "saldo": 0}
    trava = threading.Lock()

    def falhou(etapa):
        with trava:
            falhas[etapa] += 1

    # Warm-up: JIT, connection pools and the first query plans, outside the measurement.
    for i in range(10):
        status, texto, _ = cliente.com_chave("POST", "/api/v1/usuarios", json.dumps(
            {"nome": "Aquecimento", "email": f"aq-{rodada}-{i}@exemplo.com", "chavePix": f"aq-{rodada}-{i}@exemplo.com"}))
        if status == 201:
            usuario = json.loads(texto)["id"]
            pedido = f"AQ-{rodada}-{i}"
            cliente.webhook(json.dumps({"tipo": "COMPRA_FEITA", "pedido": pedido, "usuarioId": usuario, "valor": 100.00}))
            aguardar(cliente, usuario, "pendente", 30)

    print(f"[{opcoes.rotulo}] 1/4 cadastro de {opcoes.compras} usuários")

    def cadastrar(i):
        email = f"carga-{rodada}-{i}@exemplo.com"
        status, texto, ms = cliente.com_chave("POST", "/api/v1/usuarios",
                                              json.dumps({"nome": "Carga", "email": email, "chavePix": email}))
        if status != 201:
            falhou("cadastro")
            return None, ms
        return json.loads(texto)["id"], ms

    cadastros, duracao = em_paralelo(range(opcoes.compras), opcoes.concorrencia, cadastrar)
    usuarios = [u for u, _ in cadastros if u]
    resultado["cadastro"] = {**resumo([ms for _, ms in cadastros]), "por_segundo": round(len(cadastros) / duracao, 1)}

    print(f"[{opcoes.rotulo}] 2-3/4 compra e confirmação de {len(usuarios)} usuários (webhook e ponta a ponta)")

    def fluxo(par):
        i, usuario = par
        pedido = f"CG-{rodada}-{i}"
        status, _, ms_compra = cliente.webhook(json.dumps(
            {"tipo": "COMPRA_FEITA", "pedido": pedido, "usuarioId": usuario, "valor": 100.00}))
        enviado = time.perf_counter() - ms_compra / 1000
        if status != 202:
            falhou("webhook")
            return None
        pendente = aguardar(cliente, usuario, "pendente", 60)
        if pendente is None:
            falhou("pendente")
            return None
        status, _, ms_confirmacao = cliente.webhook(json.dumps({"tipo": "CONFIRMADA", "pedido": pedido}))
        confirmado = time.perf_counter() - ms_confirmacao / 1000
        if status != 202:
            falhou("webhook")
            return None
        disponivel = aguardar(cliente, usuario, "disponivel", 60)
        if disponivel is None:
            falhou("disponivel")
            return None
        return ms_compra, ms_confirmacao, (pendente - enviado) * 1000, (disponivel - confirmado) * 1000

    fluxos, duracao = em_paralelo(list(enumerate(usuarios)), opcoes.concorrencia, fluxo)
    completos = [f for f in fluxos if f]
    resultado["webhook_compra"] = resumo([f[0] for f in completos])
    resultado["webhook_confirmacao"] = resumo([f[1] for f in completos])
    resultado["ponta_a_ponta_pendente"] = resumo([f[2] for f in completos])
    resultado["ponta_a_ponta_disponivel"] = resumo([f[3] for f in completos])
    resultado["fluxos_por_segundo"] = round(len(completos) / duracao, 1)

    print(f"[{opcoes.rotulo}] 4/4 {opcoes.leituras} leituras de saldo")

    def ler(i):
        status, _, ms = cliente.com_chave("GET", f"/api/v1/usuarios/{usuarios[i % len(usuarios)]}/saldo")
        if status != 200:
            falhou("saldo")
        return ms

    leituras, duracao = em_paralelo(range(opcoes.leituras), opcoes.concorrencia, ler)
    resultado["saldo"] = {**resumo(leituras), "por_segundo": round(len(leituras) / duracao, 1)}
    resultado["falhas"] = falhas
    resultado["containers"] = estatisticas_docker()

    pasta = Path(opcoes.saida)
    pasta.mkdir(parents=True, exist_ok=True)
    arquivo = pasta / f"{opcoes.rotulo}.json"
    arquivo.write_text(json.dumps(resultado, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps({k: v for k, v in resultado.items() if k != "containers"}, indent=2, ensure_ascii=False))
    print(f"Resultado salvo em {arquivo}")
    return 0 if not any(falhas.values()) else 1


if __name__ == "__main__":
    sys.exit(main())
