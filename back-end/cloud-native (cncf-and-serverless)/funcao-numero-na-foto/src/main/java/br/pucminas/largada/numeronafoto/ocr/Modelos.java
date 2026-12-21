package br.pucminas.largada.numeronafoto.ocr;

/** The reference shape of each digit, drawn from the strokes when the class loads (no file, no font). */
final class Modelos {

    private static final int ALTURA_DO_DESENHO = 100;
    private static final double ESPESSURA = 1.5;
    private static final Forma[] FORMAS = new Forma[10];

    static {
        for (int d = 0; d < 10; d++) {
            FORMAS[d] = Forma.de(desenhar(Glifos.de(d)));
        }
    }

    private Modelos() {
    }

    record Leitura(int digito, double semelhanca) {
    }

    static Leitura reconhecer(Forma forma) {
        int melhor = 0;
        double maior = -1;
        for (int d = 0; d < 10; d++) {
            double s = FORMAS[d].semelhanca(forma);
            if (s > maior) {
                maior = s;
                melhor = d;
            }
        }
        return new Leitura(melhor, maior);
    }

    /** Rasterizes the strokes by distance to each segment, then cuts the image to the ink. */
    private static boolean[][] desenhar(double[][][] tracos) {
        double escala = ALTURA_DO_DESENHO / (Glifos.ALTURA + 2 * ESPESSURA);
        int largura = (int) Math.ceil((Glifos.LARGURA + 2 * ESPESSURA) * escala);
        boolean[][] tinta = new boolean[ALTURA_DO_DESENHO][largura];
        double raio = ESPESSURA / 2;
        for (int y = 0; y < ALTURA_DO_DESENHO; y++) {
            for (int x = 0; x < largura; x++) {
                double px = x / escala - ESPESSURA;
                double py = y / escala - ESPESSURA;
                tinta[y][x] = distancia(tracos, px, py) <= raio;
            }
        }
        return Componentes.recortar(tinta);
    }

    private static double distancia(double[][][] tracos, double px, double py) {
        double menor = Double.MAX_VALUE;
        for (double[][] traco : tracos) {
            for (int i = 1; i < traco.length; i++) {
                menor = Math.min(menor, distanciaAoSegmento(px, py, traco[i - 1], traco[i]));
            }
        }
        return menor;
    }

    private static double distanciaAoSegmento(double px, double py, double[] a, double[] b) {
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double t = ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy);
        t = Math.max(0, Math.min(1, t));
        double cx = a[0] + t * dx - px;
        double cy = a[1] + t * dy - py;
        return Math.sqrt(cx * cx + cy * cy);
    }
}
