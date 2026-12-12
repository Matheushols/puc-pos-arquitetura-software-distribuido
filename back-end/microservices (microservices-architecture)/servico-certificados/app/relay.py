"""The outbox relay: sends pending events in order and marks them as sent. SKIP LOCKED lets replicas share it."""
import logging
import threading

from sqlalchemy import text
from sqlalchemy.orm import Session, sessionmaker

from app import rastreamento
from app.banco import transacao

LOG = logging.getLogger(__name__)


def publicar_pendentes(sessoes: sessionmaker[Session], produtor, limite: int = 100) -> int:
    with transacao(sessoes) as sessao:
        pendentes = sessao.execute(text(
            "SELECT id, topico, chave, envelope, traceparent FROM outbox WHERE enviado_em IS NULL "
            "ORDER BY criado_em LIMIT :limite FOR UPDATE SKIP LOCKED"), {"limite": limite}).all()
        for evento in pendentes:
            with rastreamento.publicacao(evento.topico, evento.traceparent) as traceparent:
                cabecalhos = [("traceparent", traceparent.encode())] if traceparent else []
                produtor.produce(evento.topico, key=evento.chave.encode(), value=evento.envelope.encode(),
                                 headers=cabecalhos)
        if pendentes and produtor.flush(10) > 0:
            raise RuntimeError("O Kafka não confirmou todos os eventos; tentando de novo.")
        for evento in pendentes:
            sessao.execute(text("UPDATE outbox SET enviado_em = now() WHERE id = :id"), {"id": evento.id})
        return len(pendentes)


class Relay(threading.Thread):

    def __init__(self, bootstrap: str, sessoes: sessionmaker[Session], intervalo: float):
        super().__init__(name="relay-certificados", daemon=True)
        self.bootstrap = bootstrap
        self.sessoes = sessoes
        self.intervalo = intervalo
        self.parar = threading.Event()

    def run(self) -> None:
        from confluent_kafka import Producer

        produtor = Producer({"bootstrap.servers": self.bootstrap, "enable.idempotence": True, "acks": "all"})
        while not self.parar.is_set():
            try:
                publicar_pendentes(self.sessoes, produtor)
            except Exception:  # noqa: BLE001 - the relay never dies; it tries again on the next round
                LOG.exception("Falha no relay da outbox.")
            self.parar.wait(self.intervalo)
