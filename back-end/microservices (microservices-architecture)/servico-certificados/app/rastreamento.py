"""Section 12.1 in Python, as the Java chassis does it: the event carries the W3C traceparent, so the consumer and
the outbox relay continue the trace of the request that produced the event instead of starting a new one."""
from contextlib import contextmanager

from opentelemetry import context, propagate, trace
from opentelemetry.trace import SpanKind

TRACER = trace.get_tracer("trilha.certificados")


def _contexto(traceparent: str | None):
    return propagate.extract({"traceparent": traceparent}) if traceparent else context.Context()


@contextmanager
def processamento(topico: str, traceparent: str | None):
    """The consumer span, child of the span that published the event."""
    with TRACER.start_as_current_span(f"{topico} process", context=_contexto(traceparent), kind=SpanKind.CONSUMER,
                                      attributes={"messaging.system": "kafka", "messaging.destination.name": topico,
                                                  "messaging.operation": "process"}) as span:
        yield span


@contextmanager
def publicacao(topico: str, traceparent: str | None):
    """The relay publishes from its own thread: the stored traceparent becomes the parent of the publish span."""
    with TRACER.start_as_current_span(f"{topico} publish", context=_contexto(traceparent), kind=SpanKind.PRODUCER,
                                      attributes={"messaging.system": "kafka", "messaging.destination.name": topico,
                                                  "messaging.operation": "publish"}):
        portador: dict[str, str] = {}
        propagate.inject(portador)
        yield portador.get("traceparent") or traceparent


def traceparent_do(mensagem) -> str | None:
    for chave, valor in mensagem.headers() or []:
        if chave == "traceparent" and valor:
            return valor.decode()
    return None
