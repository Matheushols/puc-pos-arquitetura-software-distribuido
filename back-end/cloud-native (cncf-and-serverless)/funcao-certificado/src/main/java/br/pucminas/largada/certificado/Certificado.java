package br.pucminas.largada.certificado;

import java.time.Duration;

/** RF10: the content of a certificate, laid out on an A4 landscape page. */
final class Certificado {

    private Certificado() {
    }

    record Dados(String prova, String cidade, String data, int distanciaM, int numeroPeito, String nome,
                 String categoria, Integer tempoBrutoMs, Integer tempoLiquidoMs, Integer posicaoGeral,
                 Integer posicaoCategoria) {
    }

    static byte[] gerar(Dados d) {
        Pdf pdf = new Pdf()
                .faixa(0, Pdf.ALTURA - 70, Pdf.LARGURA, 70, 0.80, 0.33, 0.20)
                .retangulo(30, 30, Pdf.LARGURA - 60, Pdf.ALTURA - 130, 0.6, 1.5)
                .centralizado("CERTIFICADO DE CONCLUSÃO", Pdf.Fonte.NEGRITO, 26, Pdf.ALTURA - 48, 1)
                .centralizado("Certificamos que", Pdf.Fonte.NORMAL, 16, 420, 0.25)
                .centralizado(d.nome(), Pdf.Fonte.NEGRITO, 32, 375, 0)
                .centralizado("peito nº %d · categoria %s".formatted(d.numeroPeito(), d.categoria()), Pdf.Fonte.NORMAL, 14, 345, 0.35)
                .centralizado("concluiu a prova %s (%s), em %s, em %s.".formatted(d.prova(), distancia(d.distanciaM()),
                        d.cidade(), d.data()), Pdf.Fonte.NORMAL, 16, 300, 0.25)
                .centralizado("Tempo líquido " + tempo(d.tempoLiquidoMs()), Pdf.Fonte.NEGRITO, 30, 235, 0.80 * 0.3)
                .centralizado("Tempo bruto %s · %sº geral · %sº na categoria".formatted(tempo(d.tempoBrutoMs()),
                        valor(d.posicaoGeral()), valor(d.posicaoCategoria())), Pdf.Fonte.NORMAL, 15, 200, 0.3)
                .centralizado("Resultado oficial · Largada", Pdf.Fonte.NORMAL, 10, 50, 0.5);
        return pdf.gerar();
    }

    static String tempo(Integer ms) {
        if (ms == null) {
            return "-";
        }
        Duration d = Duration.ofMillis(ms);
        return "%d:%02d:%02d".formatted(d.toHours(), d.toMinutesPart(), d.toSecondsPart());
    }

    private static String distancia(int metros) {
        return metros % 1000 == 0 ? (metros / 1000) + " km" : String.format(java.util.Locale.ROOT, "%.1f km", metros / 1000.0);
    }

    private static String valor(Integer numero) {
        return numero == null ? "-" : numero.toString();
    }
}
