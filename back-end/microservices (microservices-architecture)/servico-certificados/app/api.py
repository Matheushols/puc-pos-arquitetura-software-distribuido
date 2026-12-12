"""FastAPI app: public verification (RN11), the student's certificates and PDF, health and metrics."""
import logging
import uuid
from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, HTTPException, Request, Response, status
from prometheus_client import CONTENT_TYPE_LATEST, generate_latest
from sqlalchemy import text
from sqlalchemy.orm import Session

from app import pdf, problemas, servico
from app.banco import criar_engine, fabrica_de_sessoes, migrar
from app.config import carregar
from app.seguranca import Usuario, aluno

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s [certificados] %(name)s: %(message)s")
LOG = logging.getLogger(__name__)


@asynccontextmanager
async def ciclo_de_vida(app: FastAPI):
    config = carregar()
    engine = criar_engine(config.database_url)
    aplicadas = migrar(engine)
    if aplicadas:
        LOG.info("Migrações aplicadas: %s", ", ".join(aplicadas))
    app.state.sessoes = fabrica_de_sessoes(engine)
    processos = []
    if config.processos_em_segundo_plano:
        from app.consumidor import Consumidor
        from app.relay import Relay

        processos = [Consumidor(config.kafka_bootstrap, app.state.sessoes, config.tentativas),
                     Relay(config.kafka_bootstrap, app.state.sessoes, config.intervalo_do_relay)]
        for processo in processos:
            processo.start()
    yield
    for processo in processos:
        processo.parar.set()
    engine.dispose()


app = FastAPI(title="Trilha - Certificados", version="1.0.0", lifespan=ciclo_de_vida)
problemas.registrar(app)


def sessao(request: Request):
    with request.app.state.sessoes() as s:
        yield s


@app.get("/health")
def saude(s: Session = Depends(sessao)):
    s.execute(text("SELECT 1"))
    return {"status": "UP"}


@app.get("/metrics")
def metricas():
    return Response(generate_latest(), media_type=CONTENT_TYPE_LATEST)


@app.get("/api/v1/certificados/verificar/{codigo}")
def verificar(codigo: str, s: Session = Depends(sessao)):
    """RN11: anyone checks a code. Only what is printed on the certificate is shown."""
    certificado = servico.por_codigo(s, codigo)
    if certificado is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, f"Nenhum certificado com o código {codigo}.")
    return {"codigo": certificado.codigo_publico, "status": certificado.status, "aluno": certificado.nome_aluno,
            "curso": certificado.titulo_curso, "instrutor": certificado.instrutor_nome,
            "cargaHoras": certificado.carga_horas, "concluidoEm": certificado.concluido_em.isoformat()}


@app.get("/api/v1/certificados")
def meus(usuario: Usuario = Depends(aluno), s: Session = Depends(sessao)):
    return [{"id": str(c.id), "codigo": c.codigo_publico, "cursoId": c.curso_id, "curso": c.titulo_curso,
             "cargaHoras": c.carga_horas, "concluidoEm": c.concluido_em.isoformat(), "status": c.status}
            for c in servico.do_aluno(s, usuario.id)]


@app.get("/api/v1/certificados/{certificado_id}/pdf")
def baixar(certificado_id: uuid.UUID, usuario: Usuario = Depends(aluno), s: Session = Depends(sessao)):
    certificado = next((c for c in servico.do_aluno(s, usuario.id) if c.id == certificado_id), None)
    if certificado is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Certificado não encontrado entre os seus.")
    return Response(pdf.gerar(certificado), media_type="application/pdf", headers={
        "Content-Disposition": f'inline; filename="certificado-{certificado.codigo_publico}.pdf"'})
