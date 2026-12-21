package br.pucminas.largada.numeronafoto.ocr;

/**
 * A baseline JPEG decoder that keeps only the luminance. ImageIO needs the native AWT libraries, which a distroless
 * native image does not have; the bib reader needs no colour anyway. Progressive files are refused: the event then
 * goes to the dead letter and the photo waits for a person (section 19).
 */
public final class Jpeg {

    private static final int[] ZIGZAG = {
            0, 1, 8, 16, 9, 2, 3, 10, 17, 24, 32, 25, 18, 11, 4, 5, 12, 19, 26, 33, 40, 48, 41, 34, 27, 20, 13, 6, 7, 14, 21,
            28, 35, 42, 49, 56, 57, 50, 43, 36, 29, 22, 15, 23, 30, 37, 44, 51, 58, 59, 52, 45, 38, 31, 39, 46, 53, 60, 61,
            54, 47, 55, 62, 63};
    private static final double[][] COSSENOS = new double[8][8];

    static {
        for (int x = 0; x < 8; x++) {
            for (int u = 0; u < 8; u++) {
                double c = u == 0 ? Math.sqrt(0.5) : 1;
                COSSENOS[x][u] = c * Math.cos((2 * x + 1) * u * Math.PI / 16) / 2;
            }
        }
    }

    /** The luminance of each pixel, row after row. */
    public record Cinza(int largura, int altura, int[] pixels) {

        public int em(int x, int y) {
            return pixels[y * largura + x];
        }
    }

    private record Componente(int id, int h, int v, int tabelaQ) {
    }

    private static final class Huffman {
        final int[] maximo = new int[18];
        final int[] minimo = new int[17];
        final int[] indice = new int[17];
        final int[] valores;

        Huffman(int[] contagens, int[] valores) {
            this.valores = valores;
            int codigo = 0;
            int k = 0;
            for (int tamanho = 1; tamanho <= 16; tamanho++) {
                indice[tamanho] = k;
                minimo[tamanho] = codigo;
                codigo += contagens[tamanho];
                k += contagens[tamanho];
                maximo[tamanho] = contagens[tamanho] == 0 ? -1 : codigo - 1;
                codigo <<= 1;
            }
            maximo[17] = Integer.MAX_VALUE;
        }
    }

    private final byte[] dados;
    private int pos;
    private final int[][] quantizacao = new int[4][64];
    private final Huffman[] dc = new Huffman[4];
    private final Huffman[] ac = new Huffman[4];
    private Componente[] componentes;
    private int largura;
    private int altura;
    private int intervaloDeReinicio;
    private int bits;
    private int bitsRestantes;

    private Jpeg(byte[] dados) {
        this.dados = dados;
    }

    public static Cinza ler(byte[] dados) {
        return new Jpeg(dados).decodificar();
    }

    private Cinza decodificar() {
        if (u8() != 0xFF || u8() != 0xD8) {
            throw new IllegalArgumentException("Nao e um JPEG");
        }
        while (pos < dados.length) {
            int marcador = proximoMarcador();
            switch (marcador) {
                case 0xC0, 0xC1 -> lerQuadro();
                case 0xC4 -> lerHuffman();
                case 0xDB -> lerQuantizacao();
                case 0xDD -> {
                    u16();
                    intervaloDeReinicio = u16();
                }
                case 0xDA -> {
                    return lerVarredura();
                }
                case 0xD9 -> throw new IllegalArgumentException("JPEG sem imagem");
                default -> {
                    if (marcador >= 0xC2 && marcador <= 0xCF && marcador != 0xC4 && marcador != 0xC8 && marcador != 0xCC) {
                        throw new IllegalArgumentException("JPEG progressivo ou sem perdas nao suportado");
                    }
                    pos += u16() - 2;
                }
            }
        }
        throw new IllegalArgumentException("JPEG truncado");
    }

    private int proximoMarcador() {
        while (u8() != 0xFF) {
            // skip filler until a marker
        }
        int marcador;
        do {
            marcador = u8();
        } while (marcador == 0xFF);
        return marcador;
    }

    private void lerQuadro() {
        u16();
        u8();
        altura = u16();
        largura = u16();
        componentes = new Componente[u8()];
        for (int i = 0; i < componentes.length; i++) {
            int id = u8();
            int amostragem = u8();
            componentes[i] = new Componente(id, amostragem >> 4, amostragem & 15, u8());
        }
    }

    private void lerHuffman() {
        int fim = pos + u16() - 2;
        while (pos < fim) {
            int classeEDestino = u8();
            int[] contagens = new int[17];
            int total = 0;
            for (int i = 1; i <= 16; i++) {
                contagens[i] = u8();
                total += contagens[i];
            }
            int[] valores = new int[total];
            for (int i = 0; i < total; i++) {
                valores[i] = u8();
            }
            Huffman tabela = new Huffman(contagens, valores);
            if (classeEDestino >> 4 == 0) {
                dc[classeEDestino & 3] = tabela;
            } else {
                ac[classeEDestino & 3] = tabela;
            }
        }
    }

    private void lerQuantizacao() {
        int fim = pos + u16() - 2;
        while (pos < fim) {
            int precisaoEDestino = u8();
            int[] tabela = quantizacao[precisaoEDestino & 3];
            for (int k = 0; k < 64; k++) {
                tabela[k] = precisaoEDestino >> 4 == 0 ? u8() : u16();
            }
        }
    }

    private Cinza lerVarredura() {
        u16();
        int quantos = u8();
        int[] tabelasDc = new int[componentes.length];
        int[] tabelasAc = new int[componentes.length];
        for (int i = 0; i < quantos; i++) {
            int id = u8();
            int tabelas = u8();
            for (int c = 0; c < componentes.length; c++) {
                if (componentes[c].id() == id) {
                    tabelasDc[c] = tabelas >> 4;
                    tabelasAc[c] = tabelas & 15;
                }
            }
        }
        pos += 3;
        if (quantos != componentes.length) {
            throw new IllegalArgumentException("JPEG com varreduras separadas nao suportado");
        }
        return lerBlocos(tabelasDc, tabelasAc);
    }

    private Cinza lerBlocos(int[] tabelasDc, int[] tabelasAc) {
        boolean umSo = componentes.length == 1;
        int hMax = umSo ? 1 : maximo(true);
        int vMax = umSo ? 1 : maximo(false);
        int mcusX = (largura + 8 * hMax - 1) / (8 * hMax);
        int mcusY = (altura + 8 * vMax - 1) / (8 * vMax);
        int larguraDoPlano = mcusX * hMax * 8;
        int[] plano = new int[larguraDoPlano * mcusY * vMax * 8];
        int[] preditos = new int[componentes.length];
        int[] coeficientes = new int[64];
        int mcu = 0;
        for (int my = 0; my < mcusY; my++) {
            for (int mx = 0; mx < mcusX; mx++) {
                if (intervaloDeReinicio > 0 && mcu > 0 && mcu % intervaloDeReinicio == 0) {
                    reiniciar(preditos);
                }
                mcu++;
                for (int c = 0; c < componentes.length; c++) {
                    Componente componente = componentes[c];
                    int h = umSo ? 1 : componente.h();
                    int v = umSo ? 1 : componente.v();
                    for (int by = 0; by < v; by++) {
                        for (int bx = 0; bx < h; bx++) {
                            preditos[c] = lerBloco(coeficientes, preditos[c], dc[tabelasDc[c]], ac[tabelasAc[c]],
                                    quantizacao[componente.tabelaQ()]);
                            if (c == 0) {
                                inverter(coeficientes, plano, larguraDoPlano, (mx * h + bx) * 8, (my * v + by) * 8);
                            }
                        }
                    }
                }
            }
        }
        return recortar(plano, larguraDoPlano);
    }

    private int maximo(boolean horizontal) {
        int maior = 1;
        for (Componente c : componentes) {
            maior = Math.max(maior, horizontal ? c.h() : c.v());
        }
        return maior;
    }

    /** The luminance plane is the first component; when it is subsampled the image would be odd, and none is. */
    private Cinza recortar(int[] plano, int larguraDoPlano) {
        int[] pixels = new int[largura * altura];
        for (int y = 0; y < altura; y++) {
            System.arraycopy(plano, y * larguraDoPlano, pixels, y * largura, largura);
        }
        return new Cinza(largura, altura, pixels);
    }

    private void reiniciar(int[] preditos) {
        bitsRestantes = 0;
        java.util.Arrays.fill(preditos, 0);
        while (pos + 1 < dados.length && !(u8At(pos) == 0xFF && u8At(pos + 1) >= 0xD0 && u8At(pos + 1) <= 0xD7)) {
            pos++;
        }
        pos += 2;
    }

    private int lerBloco(int[] coeficientes, int predito, Huffman tabelaDc, Huffman tabelaAc, int[] q) {
        java.util.Arrays.fill(coeficientes, 0);
        int tamanho = decodificar(tabelaDc);
        int atual = predito + (tamanho == 0 ? 0 : estender(receber(tamanho), tamanho));
        coeficientes[0] = atual * q[0];
        for (int k = 1; k < 64; ) {
            int rs = decodificar(tabelaAc);
            int zeros = rs >> 4;
            int s = rs & 15;
            if (s == 0) {
                if (zeros != 15) {
                    break;
                }
                k += 16;
                continue;
            }
            k += zeros;
            if (k > 63) {
                break;
            }
            coeficientes[ZIGZAG[k]] = estender(receber(s), s) * q[k];
            k++;
        }
        return atual;
    }

    /** Separable inverse DCT, rows then columns, written into the plane with the level shift. */
    private static void inverter(int[] coeficientes, int[] plano, int larguraDoPlano, int x0, int y0) {
        double[] linhas = new double[64];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                double soma = 0;
                for (int u = 0; u < 8; u++) {
                    soma += COSSENOS[x][u] * coeficientes[y * 8 + u];
                }
                linhas[y * 8 + x] = soma;
            }
        }
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 8; y++) {
                double soma = 0;
                for (int v = 0; v < 8; v++) {
                    soma += COSSENOS[y][v] * linhas[v * 8 + x];
                }
                plano[(y0 + y) * larguraDoPlano + x0 + x] = Math.max(0, Math.min(255, (int) Math.round(soma + 128)));
            }
        }
    }

    private int decodificar(Huffman tabela) {
        int codigo = 0;
        for (int tamanho = 1; tamanho <= 16; tamanho++) {
            codigo = (codigo << 1) | bit();
            if (codigo <= tabela.maximo[tamanho]) {
                return tabela.valores[tabela.indice[tamanho] + codigo - tabela.minimo[tamanho]];
            }
        }
        throw new IllegalArgumentException("Codigo de Huffman invalido");
    }

    private int receber(int quantos) {
        int valor = 0;
        for (int i = 0; i < quantos; i++) {
            valor = (valor << 1) | bit();
        }
        return valor;
    }

    private static int estender(int valor, int tamanho) {
        return valor < (1 << (tamanho - 1)) ? valor - (1 << tamanho) + 1 : valor;
    }

    /** Reads the entropy data, undoing the byte stuffing; a marker ends the data and yields zeros. */
    private int bit() {
        if (bitsRestantes == 0) {
            if (pos >= dados.length) {
                return 0;
            }
            int b = u8At(pos);
            if (b == 0xFF) {
                int seguinte = pos + 1 < dados.length ? u8At(pos + 1) : 0;
                if (seguinte != 0) {
                    return 0;
                }
                pos += 2;
            } else {
                pos++;
            }
            bits = b;
            bitsRestantes = 8;
        }
        bitsRestantes--;
        return (bits >> bitsRestantes) & 1;
    }

    private int u8At(int i) {
        return dados[i] & 0xFF;
    }

    private int u8() {
        return dados[pos++] & 0xFF;
    }

    private int u16() {
        return (u8() << 8) | u8();
    }
}
