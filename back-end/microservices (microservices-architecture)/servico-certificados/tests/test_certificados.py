"""RN10 to RN12 against a real PostgreSQL, through the consumer function and the HTTP API."""
import json
import uuid

from sqlalchemy import func, select, text

from app import consumidor
from app.modelos import Certificado
from app.pdf import html_do_certificado
from tests.conftest import conclusao, token


def certificados_de(sessoes, aluno_id):
    with sessoes() as s:
        return list(s.scalars(select(Certificado).where(Certificado.aluno_id == aluno_id)))


def eventos_na_outbox(sessoes, tipo, aluno_id):
    with sessoes() as s:
        return s.scalar(text("SELECT count(*) FROM outbox WHERE tipo = :t AND chave = :a"), {"t": tipo, "a": aluno_id})


def test_emite_com_carga_de_10_horas_e_verificacao_publica(sessoes, cliente):
    envelope = conclusao()
    assert consumidor.processar(sessoes, json.dumps(envelope)) is True
    [certificado] = certificados_de(sessoes, envelope["dados"]["alunoId"])
    assert certificado.carga_horas == 10
    assert eventos_na_outbox(sessoes, "CertificadoEmitido", certificado.aluno_id) == 1

    resposta = cliente.get(f"/api/v1/certificados/verificar/{certificado.codigo_publico.lower()}")
    assert resposta.status_code == 200
    assert resposta.json() == {"codigo": certificado.codigo_publico, "status": "VALIDO", "aluno": "Beatriz Souza",
                               "curso": "Docker do zero", "instrutor": "Paulo Mendes", "cargaHoras": 10,
                               "concluidoEm": "2026-12-19"}


def test_t15_curso_concluido_entregue_duas_vezes_gera_um_certificado(sessoes):
    envelope = conclusao()
    assert consumidor.processar(sessoes, json.dumps(envelope)) is True
    assert consumidor.processar(sessoes, json.dumps(envelope)) is False
    outro_evento_mesma_conclusao = dict(envelope, eventoId=str(uuid.uuid4()))
    consumidor.processar(sessoes, json.dumps(outro_evento_mesma_conclusao))
    assert len(certificados_de(sessoes, envelope["dados"]["alunoId"])) == 1


def test_t10_reembolso_com_certificado_emitido_revoga(sessoes, cliente):
    envelope = conclusao()
    dados = envelope["dados"]
    consumidor.processar(sessoes, json.dumps(envelope))
    revogado = {"eventoId": str(uuid.uuid4()), "tipo": "AcessoRevogado", "versao": 1,
                "ocorridoEm": "2026-12-20T10:00:00Z", "correlacaoId": str(uuid.uuid4()), "traceparent": None,
                "dados": {"matriculaId": dados["matriculaId"], "alunoId": dados["alunoId"],
                          "cursoId": dados["cursoId"], "motivo": "REEMBOLSO"}}
    assert consumidor.processar(sessoes, json.dumps(revogado)) is True
    [certificado] = certificados_de(sessoes, dados["alunoId"])
    assert certificado.status == "REVOGADO"
    assert eventos_na_outbox(sessoes, "CertificadoRevogado", dados["alunoId"]) == 1
    assert cliente.get(f"/api/v1/certificados/verificar/{certificado.codigo_publico}").json()["status"] == "REVOGADO"

    # Concluding again after buying the course again issues a new valid certificate.
    consumidor.processar(sessoes, json.dumps(dict(envelope, eventoId=str(uuid.uuid4()))))
    assert sorted(c.status for c in certificados_de(sessoes, dados["alunoId"])) == ["REVOGADO", "VALIDO"]


def test_reembolso_sem_certificado_nao_faz_nada(sessoes):
    reembolso = {"eventoId": str(uuid.uuid4()), "tipo": "Reembolsado", "versao": 1,
                 "ocorridoEm": "2026-12-08T10:00:00Z", "correlacaoId": str(uuid.uuid4()), "traceparent": None,
                 "dados": {"alunoId": "diego", "origem": "COMPRA", "referenciaId": str(uuid.uuid4()),
                           "cursoId": "docker-do-zero", "valor": 197.0}}
    assert consumidor.processar(sessoes, json.dumps(reembolso)) is True
    with sessoes() as s:
        assert s.scalar(select(func.count()).select_from(Certificado).where(Certificado.aluno_id == "diego")) == 0


def test_t22_erros_em_problem_details(cliente):
    desconhecido = cliente.get("/api/v1/certificados/verificar/TRL-0000-0000")
    assert desconhecido.status_code == 404
    assert desconhecido.headers["content-type"] == "application/problem+json"
    assert desconhecido.json()["status"] == 404
    assert desconhecido.json()["instance"] == "/api/v1/certificados/verificar/TRL-0000-0000"

    sem_token = cliente.get(f"/api/v1/certificados/{uuid.uuid4()}/pdf")
    assert sem_token.status_code == 401
    assert sem_token.headers["content-type"] == "application/problem+json"

    id_invalido = cliente.get("/api/v1/certificados/nao-e-uuid/pdf", headers=autorizacao("aluno-x"))
    assert id_invalido.status_code == 400
    assert id_invalido.json()["title"] == "Requisição inválida"

    instrutor = cliente.get("/api/v1/certificados", headers=autorizacao("paulo", perfis=("instrutor",)))
    assert instrutor.status_code == 403
    outro_emissor = cliente.get("/api/v1/certificados",
                                headers={"Authorization": "Bearer " + token("x", emissor="http://outro")})
    assert outro_emissor.status_code == 401


def test_aluno_ve_so_os_seus_e_nao_baixa_o_pdf_de_outro(sessoes, cliente):
    envelope = conclusao()
    aluno_id = envelope["dados"]["alunoId"]
    consumidor.processar(sessoes, json.dumps(envelope))
    meus = cliente.get("/api/v1/certificados", headers=autorizacao(aluno_id)).json()
    assert len(meus) == 1
    assert cliente.get(f"/api/v1/certificados/{meus[0]['id']}/pdf",
                       headers=autorizacao(str(uuid.uuid4()))).status_code == 404


def test_html_do_pdf_escapa_o_nome(sessoes):
    envelope = conclusao()
    envelope["dados"]["nomeAluno"] = "<script>Ana</script>"
    consumidor.processar(sessoes, json.dumps(envelope))
    [certificado] = certificados_de(sessoes, envelope["dados"]["alunoId"])
    pagina = html_do_certificado(certificado)
    assert "&lt;script&gt;Ana&lt;/script&gt;" in pagina
    assert "10 horas" in pagina


def test_saude(cliente):
    assert cliente.get("/health").json() == {"status": "UP"}
    assert cliente.get("/metrics").status_code == 200


def autorizacao(aluno_id, perfis=("aluno",)):
    return {"Authorization": "Bearer " + token(aluno_id, perfis)}
