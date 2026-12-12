"""The common envelope of section 16.2, the same contract the Java services follow (contratos/eventos)."""
import json
import uuid
from datetime import datetime, timezone
from typing import Any

TOPICO = "certificados"


class EventoIlegivel(Exception):
    """A message that does not follow the envelope: it goes to the DLQ without retries."""


def traceparent_atual() -> str | None:
    """The W3C traceparent of the current span, when the OpenTelemetry instrumentation is active."""
    try:
        from opentelemetry import propagate
    except ImportError:
        return None
    portador: dict[str, str] = {}
    propagate.inject(portador)
    return portador.get("traceparent")


def envelope(tipo: str, dados: dict[str, Any], correlacao_id: str | None = None) -> dict[str, Any]:
    return {
        "eventoId": str(uuid.uuid4()),
        "tipo": tipo,
        "versao": 1,
        "ocorridoEm": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
        "correlacaoId": correlacao_id or str(uuid.uuid4()),
        "traceparent": traceparent_atual(),
        "dados": dados,
    }


def ler(texto: str | bytes) -> dict[str, Any]:
    try:
        recebido = json.loads(texto)
        for campo in ("eventoId", "tipo", "dados"):
            if campo not in recebido:
                raise EventoIlegivel(f"Envelope sem o campo {campo}.")
        uuid.UUID(recebido["eventoId"])
        return recebido
    except (ValueError, TypeError) as erro:
        raise EventoIlegivel(str(erro)) from erro


def certificado_emitido(certificado) -> dict[str, Any]:
    return {
        "certificadoId": str(certificado.id),
        "codigo": certificado.codigo_publico,
        "alunoId": certificado.aluno_id,
        "cursoId": certificado.curso_id,
        "tituloCurso": certificado.titulo_curso,
    }


def certificado_revogado(certificado) -> dict[str, Any]:
    return {
        "certificadoId": str(certificado.id),
        "codigo": certificado.codigo_publico,
        "alunoId": certificado.aluno_id,
        "cursoId": certificado.curso_id,
    }
