package br.pucminas.largada.certificado;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class CertificadoTest {

    private static final Certificado.Dados DADOS = new Certificado.Dados("Corrida da Liberdade", "Belo Horizonte",
            "05/04/2027", 10000, 1234, "Conceição D'Ávila", "F35-39", 3_125_000, 3_061_000, 812, 37);

    @Test
    void gera_um_pdf_com_tabela_de_referencias_valida() {
        byte[] pdf = Certificado.gerar(DADOS);
        String texto = new String(pdf, StandardCharsets.ISO_8859_1);

        assertThat(texto).startsWith("%PDF-1.4").endsWith("%%EOF\n");
        Matcher inicio = Pattern.compile("startxref\n(\\d+)").matcher(texto);
        assertThat(inicio.find()).isTrue();
        int xref = Integer.parseInt(inicio.group(1));
        assertThat(texto.substring(xref)).startsWith("xref\n0 7\n");
        Matcher entradas = Pattern.compile("(\\d{10}) 00000 n").matcher(texto.substring(xref));
        int objeto = 1;
        while (entradas.find()) {
            assertThat(texto.substring(Integer.parseInt(entradas.group(1)))).startsWith(objeto++ + " 0 obj");
        }
        assertThat(objeto).isEqualTo(7);
    }

    @Test
    void escreve_os_dados_do_corredor_com_acentos_em_win_ansi() {
        String texto = new String(Certificado.gerar(DADOS), java.nio.charset.Charset.forName("windows-1252"));

        assertThat(texto).contains("(Conceição D'Ávila) Tj", "Tempo líquido 0:51:01", "Tempo bruto 0:52:05",
                "812º geral", "Corrida da Liberdade \\(10 km\\)");
    }

    @Test
    void centraliza_pela_largura_da_helvetica() {
        assertThat(Pdf.largura("MMMM", Pdf.Fonte.NORMAL, 10)).isEqualTo(33.32);
        assertThat(Pdf.largura("Ávila", Pdf.Fonte.NORMAL, 10)).isEqualTo(Pdf.largura("Avila", Pdf.Fonte.NORMAL, 10));
    }
}
