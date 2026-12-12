"""T24 in Python: what Certificados publishes follows contratos/eventos, and the examples it reads are understood."""
import json
import uuid
from datetime import date, datetime, timezone
from types import SimpleNamespace

import pytest
from jsonschema import Draft202012Validator, FormatChecker

from app import eventos
from tests.conftest import CONTRATOS, exemplo


def validar(tipo: str, envelope: dict) -> None:
    for nome, documento in (("Envelope", envelope), (tipo, envelope["dados"])):
        esquema = json.loads((CONTRATOS / "esquemas" / f"{nome}.json").read_text(encoding="utf-8"))
        erros = list(Draft202012Validator(esquema, format_checker=FormatChecker()).iter_errors(documento))
        assert not erros, f"{nome}: {[e.message for e in erros]}"


CERTIFICADO = SimpleNamespace(id=uuid.uuid4(), codigo_publico="TRL-7K2M-9QXA",
                              aluno_id="8d2e4f6a-1c3b-4a5d-8e7f-9a0b1c2d3e02", curso_id="docker-do-zero",
                              titulo_curso="Docker do zero")


@pytest.mark.parametrize("tipo, dados", [
    ("CertificadoEmitido", eventos.certificado_emitido(CERTIFICADO)),
    ("CertificadoRevogado", eventos.certificado_revogado(CERTIFICADO)),
])
def test_eventos_publicados_seguem_o_contrato(tipo, dados):
    validar(tipo, eventos.envelope(tipo, dados))


def test_campo_removido_quebra_o_contrato():
    dados = eventos.certificado_emitido(CERTIFICADO)
    del dados["codigo"]
    with pytest.raises(AssertionError):
        validar("CertificadoEmitido", eventos.envelope("CertificadoEmitido", dados))


@pytest.mark.parametrize("tipo, campos", [
    ("CursoConcluido", ["matriculaId", "alunoId", "nomeAluno", "cursoId", "tituloCurso", "instrutorNome",
                        "duracaoTotalSegundos", "concluidoEm"]),
    ("AcessoRevogado", ["alunoId", "cursoId"]),
    ("Reembolsado", ["alunoId", "origem"]),
])
def test_le_os_exemplos_que_consome(tipo, campos):
    envelope = eventos.ler(json.dumps(exemplo(tipo)))
    for campo in campos:
        assert campo in envelope["dados"]
    if tipo == "CursoConcluido":
        assert date.fromisoformat(envelope["dados"]["concluidoEm"]) == date(2026, 12, 19)


def test_envelope_ilegivel():
    with pytest.raises(eventos.EventoIlegivel):
        eventos.ler(b"{nao e json")
    with pytest.raises(eventos.EventoIlegivel):
        eventos.ler(json.dumps({"tipo": "CursoConcluido"}))


def test_rastro_continua_o_traceparent_do_evento():
    from opentelemetry.sdk.trace import TracerProvider

    from app import rastreamento

    rastreamento.TRACER = TracerProvider().get_tracer("teste")
    pai = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01"
    with rastreamento.processamento("aprendizado", pai) as span:
        assert format(span.get_span_context().trace_id, "032x") == "4bf92f3577b34da6a3ce929d0e0e4736"
        assert eventos.traceparent_atual().split("-")[1] == "4bf92f3577b34da6a3ce929d0e0e4736"
    with rastreamento.publicacao("certificados", pai) as traceparent:
        assert traceparent.split("-")[1] == "4bf92f3577b34da6a3ce929d0e0e4736"
