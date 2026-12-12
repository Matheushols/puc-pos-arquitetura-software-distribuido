"""Use cases: issue on CursoConcluido (RN10), revoke on refund (RN12). Each runs in the consumer's transaction."""
import json
import logging
import uuid
from datetime import date, datetime, timezone

from sqlalchemy import select, text
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app import eventos
from app.dominio import Status, carga_horas, gerar_codigo
from app.modelos import Certificado

LOG = logging.getLogger(__name__)


def publicar(sessao: Session, tipo: str, chave: str, dados: dict, correlacao_id: str | None) -> None:
    """Transactional outbox: the event is saved with the change; the relay sends it to Kafka."""
    env = eventos.envelope(tipo, dados, correlacao_id)
    sessao.execute(text(
        "INSERT INTO outbox (id, topico, chave, tipo, envelope, traceparent) "
        "VALUES (:id, :topico, :chave, :tipo, :envelope, :traceparent)"), {
        "id": env["eventoId"], "topico": eventos.TOPICO, "chave": chave, "tipo": tipo,
        "envelope": json.dumps(env, ensure_ascii=False), "traceparent": env["traceparent"]})


def emitir(sessao: Session, dados: dict, correlacao_id: str | None = None) -> Certificado | None:
    """RN10. A second CursoConcluido for the same student and course issues nothing (T15)."""
    existente = sessao.scalar(select(Certificado).where(
        Certificado.aluno_id == dados["alunoId"], Certificado.curso_id == dados["cursoId"],
        Certificado.status == Status.VALIDO.value))
    if existente is not None:
        return None
    for _ in range(5):
        certificado = Certificado(
            id=uuid.uuid4(), codigo_publico=gerar_codigo(), matricula_id=uuid.UUID(dados["matriculaId"]),
            aluno_id=dados["alunoId"], curso_id=dados["cursoId"], nome_aluno=dados["nomeAluno"],
            titulo_curso=dados["tituloCurso"], instrutor_nome=dados["instrutorNome"],
            carga_horas=carga_horas(dados["duracaoTotalSegundos"]),
            concluido_em=date.fromisoformat(dados["concluidoEm"]), status=Status.VALIDO.value,
            emitido_em=datetime.now(timezone.utc))
        try:
            with sessao.begin_nested():
                sessao.add(certificado)
                sessao.flush()
        except IntegrityError as erro:
            if "codigo_publico" in str(erro.orig):
                continue  # one in 30^8: draw another code
            raise
        publicar(sessao, "CertificadoEmitido", certificado.aluno_id, eventos.certificado_emitido(certificado),
                 correlacao_id)
        LOG.info("Certificado %s emitido para o curso %s.", certificado.codigo_publico, certificado.curso_id)
        return certificado
    raise RuntimeError("Não foi possível gerar um código público único.")


def revogar(sessao: Session, aluno_id: str, curso_id: str, correlacao_id: str | None = None) -> Certificado | None:
    """RN12: the refund undid the access; the public check now answers REVOGADO (T10)."""
    certificado = sessao.scalar(select(Certificado).where(
        Certificado.aluno_id == aluno_id, Certificado.curso_id == curso_id,
        Certificado.status == Status.VALIDO.value).with_for_update())
    if certificado is None:
        return None
    certificado.status = Status.REVOGADO.value
    certificado.revogado_em = datetime.now(timezone.utc)
    publicar(sessao, "CertificadoRevogado", certificado.aluno_id, eventos.certificado_revogado(certificado),
             correlacao_id)
    LOG.info("Certificado %s revogado.", certificado.codigo_publico)
    return certificado


def por_codigo(sessao: Session, codigo: str) -> Certificado | None:
    return sessao.scalar(select(Certificado).where(Certificado.codigo_publico == codigo.upper()))


def do_aluno(sessao: Session, aluno_id: str) -> list[Certificado]:
    return list(sessao.scalars(select(Certificado).where(Certificado.aluno_id == aluno_id)
                               .order_by(Certificado.emitido_em.desc())))
