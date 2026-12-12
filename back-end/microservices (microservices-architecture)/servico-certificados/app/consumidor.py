"""The idempotent consumer of section 9.3 with confluent-kafka: one transaction records the event and applies it."""
import logging
import threading

from sqlalchemy import text
from sqlalchemy.orm import Session, sessionmaker

from app import eventos, rastreamento, servico
from app.banco import transacao

LOG = logging.getLogger(__name__)
CONSUMIDOR = "certificados"
TOPICOS = ["aprendizado", "assinaturas"]


def aplicar(sessao: Session, envelope: dict) -> None:
    dados = envelope["dados"]
    correlacao = envelope.get("correlacaoId")
    match envelope["tipo"]:
        case "CursoConcluido":
            servico.emitir(sessao, dados, correlacao)
        case "AcessoRevogado":
            servico.revogar(sessao, dados["alunoId"], dados["cursoId"], correlacao)
        case "Reembolsado" if dados.get("cursoId"):
            servico.revogar(sessao, dados["alunoId"], dados["cursoId"], correlacao)


def processar(sessoes: sessionmaker[Session], valor: str | bytes) -> bool:
    """@return False when the event was a repeat and changed nothing."""
    envelope = eventos.ler(valor)
    if envelope["tipo"] not in ("CursoConcluido", "AcessoRevogado", "Reembolsado"):
        return False
    with transacao(sessoes) as sessao:
        novo = sessao.execute(text(
            "INSERT INTO evento_processado (consumidor, evento_id) VALUES (:c, :e) ON CONFLICT DO NOTHING"),
            {"c": CONSUMIDOR, "e": envelope["eventoId"]}).rowcount == 1
        if not novo:
            LOG.debug("%s %s repetido, descartado.", envelope["tipo"], envelope["eventoId"])
            return False
        aplicar(sessao, envelope)
        return True


class Consumidor(threading.Thread):
    """Reads in a background thread; after the attempts, the message goes to <topic>.dlq."""

    def __init__(self, bootstrap: str, sessoes: sessionmaker[Session], tentativas: int):
        super().__init__(name="consumidor-certificados", daemon=True)
        self.bootstrap = bootstrap
        self.sessoes = sessoes
        self.tentativas = tentativas
        self.parar = threading.Event()

    def run(self) -> None:
        from confluent_kafka import Consumer, Producer

        consumidor = Consumer({"bootstrap.servers": self.bootstrap, "group.id": CONSUMIDOR,
                               "auto.offset.reset": "earliest", "enable.auto.commit": False})
        dlq = Producer({"bootstrap.servers": self.bootstrap})
        consumidor.subscribe(TOPICOS)
        try:
            while not self.parar.is_set():
                mensagem = consumidor.poll(0.5)
                if mensagem is None:
                    continue
                if mensagem.error():
                    LOG.warning("Erro do Kafka: %s", mensagem.error())
                    continue
                self._tratar(mensagem, dlq)
                consumidor.commit(message=mensagem, asynchronous=False)
        finally:
            consumidor.close()

    def _tratar(self, mensagem, dlq) -> None:
        for tentativa in range(1, self.tentativas + 1):
            try:
                with rastreamento.processamento(mensagem.topic(), rastreamento.traceparent_do(mensagem)):
                    processar(self.sessoes, mensagem.value())
                return
            except eventos.EventoIlegivel as erro:
                LOG.error("Evento ilegível, direto para a DLQ: %s", erro)
                break
            except Exception:  # noqa: BLE001 - any failure is retried, then dead-lettered
                LOG.exception("Falha ao processar (tentativa %d de %d).", tentativa, self.tentativas)
                self.parar.wait(0.5 * tentativa)
        dlq.produce(mensagem.topic() + ".dlq", key=mensagem.key(), value=mensagem.value(),
                    headers=[("trilha-consumidor", CONSUMIDOR.encode())])
        dlq.flush(5)
