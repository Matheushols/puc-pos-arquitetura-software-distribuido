"""PDF of the certificate with WeasyPrint (section 11.3). Imported only when a PDF is asked for: its system
libraries (Pango) exist in the image, not necessarily where the tests run."""
import html
import os
from string import Template
from importlib import resources

from app.modelos import Certificado


def html_do_certificado(certificado: Certificado) -> str:
    modelo = resources.files("app.modelos_de_pdf").joinpath("certificado.html").read_text(encoding="utf-8")
    aviso = '<p class="revogado">REVOGADO</p>' if certificado.status == "REVOGADO" else ""
    return Template(modelo).substitute(
        nome_aluno=html.escape(certificado.nome_aluno), titulo_curso=html.escape(certificado.titulo_curso),
        instrutor_nome=html.escape(certificado.instrutor_nome), carga_horas=certificado.carga_horas,
        concluido_em=certificado.concluido_em.strftime("%d/%m/%Y"), codigo=certificado.codigo_publico,
        url_publica=os.getenv("URL_PUBLICA", "http://localhost:8080"), aviso=aviso)


def gerar(certificado: Certificado) -> bytes:
    from weasyprint import HTML

    return HTML(string=html_do_certificado(certificado)).write_pdf()
