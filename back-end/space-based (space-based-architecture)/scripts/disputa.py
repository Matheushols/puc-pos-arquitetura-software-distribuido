"""Section 19.8, step 5: N people, each admitted from the waiting room, ask for the same seat at the same instant.

    python scripts/disputa.py CI-C-12-19 200      # expected: 1 x 201 and 199 x 409

Only the standard library. PLATEIA_URL changes the entry (default http://localhost:8080). From one machine, the
Nginx limit per IP must be raised first (NGINX_LIMITE_POR_IP in .env, then docker compose up -d nginx).
"""
import json
import os
import random
import sys
import threading
import time
import urllib.error
import urllib.request
import uuid
from collections import Counter
from concurrent.futures import ThreadPoolExecutor

URL = os.environ.get("PLATEIA_URL", "http://localhost:8080")
SHOW = os.environ.get("PLATEIA_SHOW", "turne-horizonte")


def cpf_valido(base):
    digitos = [int(c) for c in f"{base:09d}"]
    for peso in (10, 11):
        soma = sum(d * (peso - i) for i, d in enumerate(digitos))
        resto = soma * 10 % 11
        digitos.append(0 if resto == 10 else resto)
    return "".join(map(str, digitos))


def chamar(metodo, caminho, corpo=None, cabecalhos=None):
    dados = json.dumps(corpo).encode() if corpo is not None else None
    pedido = urllib.request.Request(URL + caminho, data=dados, method=metodo)
    pedido.add_header("Content-Type", "application/json")
    for nome, valor in (cabecalhos or {}).items():
        pedido.add_header(nome, valor)
    try:
        with urllib.request.urlopen(pedido, timeout=30) as resposta:
            return resposta.status, json.loads(resposta.read() or b"null")
    except urllib.error.HTTPError as erro:
        conteudo = erro.read()
        try:
            return erro.code, json.loads(conteudo or b"null")
        except ValueError:
            # Nginx answers in HTML when no unit could take the request (502/504).
            return erro.code, {"erro": conteudo.decode(errors="replace")[:200]}


def chamar_de_novo(metodo, caminho, corpo=None, cabecalhos=None, tentativas=10):
    """What the app does (section 10.2): a unit that fell gives an error, and the same request goes again."""
    for tentativa in range(tentativas):
        try:
            status, resposta = chamar(metodo, caminho, corpo, cabecalhos)
            if status not in (502, 503, 504) or tentativa == tentativas - 1:
                return status, resposta
        except OSError:
            if tentativa == tentativas - 1:
                raise
        time.sleep(1)


def admitir(cpf, dispositivo):
    status, entrada = chamar_de_novo("POST", f"/api/v1/shows/{SHOW}/fila", {"cpf": cpf, "dispositivo": dispositivo})
    if status >= 400:
        raise RuntimeError(f"fila recusou {cpf}: {status} {entrada}")
    while True:
        status, posicao = chamar_de_novo("GET", f"/api/v1/fila/{entrada['tokenFila']}")
        if posicao.get("estado") == "ADMITIDO":
            return posicao["tokenAdmissao"]
        if posicao.get("estado") not in ("ANTESSALA", "AGUARDANDO"):
            raise RuntimeError(f"{cpf} não pode reservar: {posicao}")
        time.sleep(1)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    lugar = sys.argv[1] if len(sys.argv) > 1 else "CI-C-12-19"
    pessoas = int(sys.argv[2]) if len(sys.argv) > 2 else 200
    setor = lugar.split("-")[0]
    inicio_cpf = random.randint(100_000_000, 900_000_000)
    compradores = [(cpf_valido(inicio_cpf + i), f"disputa-{uuid.uuid4()}") for i in range(pessoas)]

    print(f"Admitindo {pessoas} pessoas pela sala de espera...")
    with ThreadPoolExecutor(max_workers=50) as threads:
        tokens = list(threads.map(lambda c: admitir(*c), compradores))

    largada = threading.Barrier(pessoas)

    def reservar(indice):
        cpf, dispositivo = compradores[indice]
        largada.wait()
        status, corpo = chamar_de_novo("POST", "/api/v1/reservas",
                                       {"setorId": setor, "itens": [{"lugarId": lugar, "tipo": "INTEIRA", "cpf": cpf}]},
                                       {"Authorization": f"Bearer {tokens[indice]}", "X-Dispositivo": dispositivo,
                                        "Idempotency-Key": str(uuid.uuid4())})
        return status, corpo

    print(f"Disparando {pessoas} reservas simultâneas para {lugar}...")
    with ThreadPoolExecutor(max_workers=pessoas) as threads:
        respostas = list(threads.map(reservar, range(pessoas)))

    contagem = Counter(status for status, _ in respostas)
    # A retried request whose first try won comes back as 200 with the same reservation: it is the winner too.
    contagem[201] += contagem.pop(200, 0)
    print("Respostas:", dict(sorted(contagem.items())))
    vencedora = next((corpo for status, corpo in respostas if status in (200, 201)), None)
    if vencedora:
        print("Reserva vencedora:", vencedora["reservaId"], "total", vencedora["total"])
    sugestoes = next((corpo.get("sugestoes") for status, corpo in respostas if status == 409), None)
    if sugestoes:
        print("Sugestões para quem perdeu:", sugestoes)
    sys.exit(0 if contagem.get(201) == 1 else 1)


if __name__ == "__main__":
    main()
