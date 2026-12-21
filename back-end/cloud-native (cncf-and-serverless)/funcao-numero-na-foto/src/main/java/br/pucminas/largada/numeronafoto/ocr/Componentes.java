package br.pucminas.largada.numeronafoto.ocr;

import java.util.ArrayList;
import java.util.List;

/** Separates the dark marks of an image: a printed digit is one connected blob of ink. */
final class Componentes {

    private Componentes() {
    }

    record Caixa(int x, int y, int largura, int altura, int tinta) {

        int direita() {
            return x + largura;
        }

        double preenchimento() {
            return (double) tinta / (largura * altura);
        }
    }

    /** Otsu: the threshold that best splits the histogram in two, so the same code works in sun and in shade. */
    static boolean[][] binarizar(Jpeg.Cinza imagem) {
        int[] histograma = new int[256];
        for (int p : imagem.pixels()) {
            histograma[p]++;
        }
        int total = imagem.pixels().length;
        double somaTotal = 0;
        for (int i = 0; i < 256; i++) {
            somaTotal += i * (double) histograma[i];
        }
        double somaFundo = 0;
        int pesoFundo = 0;
        double melhor = -1;
        int limiar = 128;
        for (int t = 0; t < 256; t++) {
            pesoFundo += histograma[t];
            if (pesoFundo == 0 || pesoFundo == total) {
                continue;
            }
            somaFundo += t * (double) histograma[t];
            double mediaFundo = somaFundo / pesoFundo;
            double mediaFrente = (somaTotal - somaFundo) / (total - pesoFundo);
            double entre = (double) pesoFundo * (total - pesoFundo) * Math.pow(mediaFundo - mediaFrente, 2);
            if (entre > melhor) {
                melhor = entre;
                limiar = t;
            }
        }
        boolean[][] tinta = new boolean[imagem.altura()][imagem.largura()];
        for (int y = 0; y < imagem.altura(); y++) {
            for (int x = 0; x < imagem.largura(); x++) {
                tinta[y][x] = imagem.em(x, y) <= limiar;
            }
        }
        return tinta;
    }

    /** Every 8-connected blob of ink, with an explicit stack: a recursive fill overflows on a dark background. */
    static List<Caixa> encontrar(boolean[][] tinta) {
        int altura = tinta.length;
        int largura = tinta[0].length;
        boolean[] visto = new boolean[altura * largura];
        int[] pilha = new int[altura * largura];
        List<Caixa> caixas = new ArrayList<>();
        for (int inicio = 0; inicio < visto.length; inicio++) {
            if (visto[inicio] || !tinta[inicio / largura][inicio % largura]) {
                continue;
            }
            int topo = 0;
            pilha[topo++] = inicio;
            visto[inicio] = true;
            int x0 = largura, y0 = altura, x1 = -1, y1 = -1, contados = 0;
            while (topo > 0) {
                int atual = pilha[--topo];
                int x = atual % largura;
                int y = atual / largura;
                contados++;
                x0 = Math.min(x0, x);
                x1 = Math.max(x1, x);
                y0 = Math.min(y0, y);
                y1 = Math.max(y1, y);
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        int ny = y + dy;
                        if (nx >= 0 && ny >= 0 && nx < largura && ny < altura) {
                            int vizinho = ny * largura + nx;
                            if (!visto[vizinho] && tinta[ny][nx]) {
                                visto[vizinho] = true;
                                pilha[topo++] = vizinho;
                            }
                        }
                    }
                }
            }
            caixas.add(new Caixa(x0, y0, x1 - x0 + 1, y1 - y0 + 1, contados));
        }
        return caixas;
    }

    static boolean[][] recortar(boolean[][] tinta, Caixa caixa) {
        boolean[][] recorte = new boolean[caixa.altura()][caixa.largura()];
        for (int y = 0; y < caixa.altura(); y++) {
            System.arraycopy(tinta[caixa.y() + y], caixa.x(), recorte[y], 0, caixa.largura());
        }
        return recorte;
    }

    /** Cuts a drawing to the box of its ink. */
    static boolean[][] recortar(boolean[][] tinta) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = -1, y1 = -1;
        for (int y = 0; y < tinta.length; y++) {
            for (int x = 0; x < tinta[y].length; x++) {
                if (tinta[y][x]) {
                    x0 = Math.min(x0, x);
                    x1 = Math.max(x1, x);
                    y0 = Math.min(y0, y);
                    y1 = Math.max(y1, y);
                }
            }
        }
        return recortar(tinta, new Caixa(x0, y0, x1 - x0 + 1, y1 - y0 + 1, 0));
    }
}
