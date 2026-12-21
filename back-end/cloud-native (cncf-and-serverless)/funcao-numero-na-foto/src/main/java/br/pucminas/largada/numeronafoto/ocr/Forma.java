package br.pucminas.largada.numeronafoto.ocr;

/**
 * The shape of one character, reduced to a grid that keeps its proportion: a narrow 1 stays narrow. Two shapes are
 * compared by correlation, which ignores how thick the strokes are.
 */
final class Forma {

    static final int COLUNAS = 10;
    static final int LINHAS = 14;

    private final double[] celulas;

    private Forma(double[] celulas) {
        this.celulas = celulas;
    }

    /** @param marcado marcado[y][x] true where the character has ink, already cut to its box */
    static Forma de(boolean[][] marcado) {
        int altura = marcado.length;
        int largura = marcado[0].length;
        double escala = (double) LINHAS / altura;
        double larguraNaGrade = Math.min(COLUNAS, largura * escala);
        double margem = (COLUNAS - larguraNaGrade) / 2;
        double[] soma = new double[COLUNAS * LINHAS];
        double[] conta = new double[COLUNAS * LINHAS];
        for (int y = 0; y < altura; y++) {
            int linha = Math.min(LINHAS - 1, (int) (y * escala));
            for (int x = 0; x < largura; x++) {
                int coluna = Math.min(COLUNAS - 1, (int) (margem + x * larguraNaGrade / largura));
                conta[linha * COLUNAS + coluna]++;
                if (marcado[y][x]) {
                    soma[linha * COLUNAS + coluna]++;
                }
            }
        }
        double[] celulas = new double[soma.length];
        for (int i = 0; i < soma.length; i++) {
            celulas[i] = conta[i] == 0 ? 0 : soma[i] / conta[i];
        }
        return new Forma(normalizar(celulas));
    }

    /** Mean zero and length one: the dot product of two shapes is then their correlation. */
    private static double[] normalizar(double[] valores) {
        double media = 0;
        for (double v : valores) {
            media += v;
        }
        media /= valores.length;
        double norma = 0;
        double[] centrados = new double[valores.length];
        for (int i = 0; i < valores.length; i++) {
            centrados[i] = valores[i] - media;
            norma += centrados[i] * centrados[i];
        }
        norma = Math.sqrt(norma);
        for (int i = 0; i < centrados.length; i++) {
            centrados[i] = norma == 0 ? 0 : centrados[i] / norma;
        }
        return centrados;
    }

    double semelhanca(Forma outra) {
        double produto = 0;
        for (int i = 0; i < celulas.length; i++) {
            produto += celulas[i] * outra.celulas[i];
        }
        return produto;
    }
}
