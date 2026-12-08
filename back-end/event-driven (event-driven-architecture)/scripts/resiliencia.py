#!/usr/bin/env python3
"""What happens to a purchase when Carteira is down: does its cashback reach the balance once Carteira is back?

    python scripts/resiliencia.py --rotulo kafka-redis

It registers a user, stops the carteira container, sends COMPRA_FEITA, starts carteira again and waits up to
--espera seconds for the pending cashback. The result goes to docs/desempenho/resiliencia-<rotulo>.json.
"""
import argparse
import json
import subprocess
import sys
import time
import uuid
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from desempenho import Cliente  # noqa: E402


def compose(*argumentos):
    subprocess.run(["docker", "compose", *argumentos], check=True, capture_output=True)


def saudavel(cliente, usuario):
    status, _, _ = cliente.com_chave("GET", f"/api/v1/usuarios/{usuario}/saldo")
    return status == 200


def main():
    argumentos = argparse.ArgumentParser()
    argumentos.add_argument("--rotulo", required=True)
    argumentos.add_argument("--url", default="http://localhost:8080")
    argumentos.add_argument("--espera", type=int, default=90)
    opcoes = argumentos.parse_args()
    cliente = Cliente(opcoes.url)
    rodada = uuid.uuid4().hex[:8]

    email = f"resiliencia-{rodada}@exemplo.com"
    status, texto, _ = cliente.com_chave("POST", "/api/v1/usuarios",
                                         json.dumps({"nome": "Resiliencia", "email": email, "chavePix": email}))
    assert status == 201, texto
    usuario = json.loads(texto)["id"]
    time.sleep(2)

    compose("stop", "carteira")
    status_webhook, texto_webhook, ms = cliente.webhook(json.dumps(
        {"tipo": "COMPRA_FEITA", "pedido": f"RS-{rodada}", "usuarioId": usuario, "valor": 100.00}))
    compose("start", "carteira")
    inicio = time.perf_counter()
    while not saudavel(cliente, usuario) and time.perf_counter() - inicio < 120:
        time.sleep(1)

    pendente = None
    limite = time.perf_counter() + opcoes.espera
    while time.perf_counter() < limite:
        _, texto, _ = cliente.com_chave("GET", f"/api/v1/usuarios/{usuario}/saldo")
        pendente = float(json.loads(texto)["pendente"])
        if pendente > 0:
            break
        time.sleep(1)

    resultado = {"rotulo": opcoes.rotulo, "webhook_com_carteira_fora": status_webhook,
                 "webhook_ms": round(ms, 1), "resposta_webhook": json.loads(texto_webhook),
                 "pendente_depois_de_voltar": pendente,
                 "segundos_ate_o_cashback": round(time.perf_counter() - inicio, 1) if pendente else None}
    pasta = Path("docs/desempenho")
    pasta.mkdir(parents=True, exist_ok=True)
    (pasta / f"resiliencia-{opcoes.rotulo}.json").write_text(json.dumps(resultado, indent=2, ensure_ascii=False),
                                                              encoding="utf-8")
    print(json.dumps(resultado, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
