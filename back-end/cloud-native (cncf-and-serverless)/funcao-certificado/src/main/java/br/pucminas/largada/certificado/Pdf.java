package br.pucminas.largada.certificado;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/**
 * A one-page PDF written by hand. Helvetica is one of the standard fonts every reader has, so nothing is embedded
 * and no font file has to exist in the image; text is centred with the font's published widths.
 */
final class Pdf {

    static final double LARGURA = 842;
    static final double ALTURA = 595;
    private static final Charset WIN_ANSI = Charset.forName("windows-1252");

    /** Advance widths of Helvetica for the characters 32 to 126, in thousandths of the font size (Adobe AFM). */
    private static final int[] HELVETICA = {
            278, 278, 355, 556, 556, 889, 667, 191, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556, 556, 556, 556,
            556, 556, 556, 556, 278, 278, 584, 584, 584, 556, 1015, 667, 667, 722, 722, 667, 611, 778, 722, 278, 500, 667,
            556, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 278, 278, 278, 469, 556, 333, 556,
            556, 500, 556, 556, 278, 556, 556, 222, 222, 500, 222, 833, 556, 556, 556, 556, 333, 500, 278, 556, 500, 722,
            500, 500, 500, 334, 260, 334, 584};
    /** Helvetica-Bold, same range. */
    private static final int[] HELVETICA_NEGRITO = {
            278, 333, 474, 556, 556, 889, 722, 238, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556, 556, 556, 556,
            556, 556, 556, 556, 333, 333, 584, 584, 584, 611, 975, 722, 722, 722, 722, 667, 611, 778, 722, 278, 556, 722,
            611, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 333, 278, 333, 584, 556, 333, 556,
            611, 556, 611, 556, 333, 611, 611, 278, 278, 556, 278, 889, 611, 611, 611, 611, 389, 556, 333, 611, 556, 778,
            556, 556, 500, 389, 280, 389, 584};

    private final StringBuilder conteudo = new StringBuilder();

    enum Fonte {
        NORMAL("F1", HELVETICA), NEGRITO("F2", HELVETICA_NEGRITO);

        final String nome;
        final int[] larguras;

        Fonte(String nome, int[] larguras) {
            this.nome = nome;
            this.larguras = larguras;
        }
    }

    Pdf retangulo(double x, double y, double largura, double altura, double cinza, double espessura) {
        conteudo.append("%.3f G %.2f w %.2f %.2f %.2f %.2f re S\n".formatted(cinza, espessura, x, y, largura, altura)
                .replace(',', '.'));
        return this;
    }

    Pdf faixa(double x, double y, double largura, double altura, double r, double g, double b) {
        conteudo.append("%.3f %.3f %.3f rg %.2f %.2f %.2f %.2f re f\n".formatted(r, g, b, x, y, largura, altura)
                .replace(',', '.'));
        return this;
    }

    /** A line of text centred on the page, at height y from the bottom. */
    Pdf centralizado(String texto, Fonte fonte, double tamanho, double y, double cinza) {
        double x = (LARGURA - largura(texto, fonte, tamanho)) / 2;
        conteudo.append("BT %.3f g /%s %.1f Tf %.2f %.2f Td (".formatted(cinza, fonte.nome, tamanho, x, y).replace(',', '.'))
                .append(escapar(texto)).append(") Tj ET\n");
        return this;
    }

    static double largura(String texto, Fonte fonte, double tamanho) {
        double total = 0;
        for (char c : base(texto).toCharArray()) {
            total += c >= 32 && c <= 126 ? fonte.larguras[c - 32] : 556;
        }
        return total * tamanho / 1000;
    }

    /** An accented letter is as wide as its base letter in Helvetica; close enough to centre a line. */
    private static String base(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private static String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    byte[] gerar() {
        List<byte[]> objetos = new ArrayList<>();
        objetos.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        objetos.add(ascii("<< /Type /Pages /Kids [3 0 R] /Count 1 >>"));
        objetos.add(ascii(("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %d %d] /Contents 4 0 R "
                + "/Resources << /Font << /F1 5 0 R /F2 6 0 R >> >> >>").formatted((int) LARGURA, (int) ALTURA)));
        byte[] fluxo = conteudo.toString().getBytes(WIN_ANSI);
        ByteArrayOutputStream conteudoDaPagina = new ByteArrayOutputStream();
        conteudoDaPagina.writeBytes(ascii("<< /Length " + fluxo.length + " >>\nstream\n"));
        conteudoDaPagina.writeBytes(fluxo);
        conteudoDaPagina.writeBytes(ascii("\nendstream"));
        objetos.add(conteudoDaPagina.toByteArray());
        objetos.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
        objetos.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        pdf.writeBytes(ascii("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n"));
        List<Integer> posicoes = new ArrayList<>();
        for (int i = 0; i < objetos.size(); i++) {
            posicoes.add(pdf.size());
            pdf.writeBytes(ascii((i + 1) + " 0 obj\n"));
            pdf.writeBytes(objetos.get(i));
            pdf.writeBytes(ascii("\nendobj\n"));
        }
        int tabela = pdf.size();
        StringBuilder xref = new StringBuilder("xref\n0 " + (objetos.size() + 1) + "\n0000000000 65535 f \n");
        posicoes.forEach(p -> xref.append("%010d 00000 n \n".formatted(p)));
        xref.append("trailer\n<< /Size ").append(objetos.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(tabela).append("\n%%EOF\n");
        pdf.writeBytes(ascii(xref.toString()));
        return pdf.toByteArray();
    }

    private static byte[] ascii(String texto) {
        return texto.getBytes(WIN_ANSI);
    }
}
