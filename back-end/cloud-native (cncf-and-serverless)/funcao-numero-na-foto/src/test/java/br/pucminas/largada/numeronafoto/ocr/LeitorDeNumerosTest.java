package br.pucminas.largada.numeronafoto.ocr;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class LeitorDeNumerosTest {

    /** Distance between digits, in digit heights: printed bibs leave a gap, so the digits never touch. */
    static final double ESPACAMENTO = 0.85;

    @ParameterizedTest
    @ValueSource(ints = {7, 42, 108, 1234, 5690, 23187, 9999, 3601})
    void le_o_numero_de_um_peito_na_foto(int numero) throws IOException {
        byte[] foto = jpeg(fotoComPeitos(new int[]{numero}, new Random(numero)), 0.85f);

        assertThat(LeitorDeNumeros.ler(Jpeg.ler(foto))).extracting(LeitorDeNumeros.NumeroLido::numero).containsExactly(numero);
    }

    @Test
    void le_varios_corredores_na_mesma_foto() throws IOException {
        byte[] foto = jpeg(fotoComPeitos(new int[]{315, 2048, 77}, new Random(1)), 0.8f);

        assertThat(LeitorDeNumeros.ler(Jpeg.ler(foto))).extracting(LeitorDeNumeros.NumeroLido::numero)
                .containsExactlyInAnyOrder(315, 2048, 77);
    }

    @Test
    void foto_sem_peito_nao_tem_numero() throws IOException {
        byte[] foto = jpeg(fotoComPeitos(new int[0], new Random(2)), 0.8f);

        assertThat(LeitorDeNumeros.ler(Jpeg.ler(foto))).isEmpty();
    }

    @Test
    void decodifica_a_luminancia_como_o_imageio() throws IOException {
        BufferedImage original = fotoComPeitos(new int[]{123}, new Random(3));
        byte[] arquivo = jpeg(original, 0.9f);
        BufferedImage referencia = ImageIO.read(new java.io.ByteArrayInputStream(arquivo));

        Jpeg.Cinza lida = Jpeg.ler(arquivo);

        assertThat(lida.largura()).isEqualTo(referencia.getWidth());
        long diferenca = 0;
        for (int y = 0; y < lida.altura(); y++) {
            for (int x = 0; x < lida.largura(); x++) {
                int rgb = referencia.getRGB(x, y);
                int luma = (int) Math.round(0.299 * (rgb >> 16 & 255) + 0.587 * (rgb >> 8 & 255) + 0.114 * (rgb & 255));
                diferenca += Math.abs(luma - lida.em(x, y));
            }
        }
        assertThat((double) diferenca / (lida.largura() * lida.altura())).isLessThan(4);
    }

    /** The same picture the photographer simulator makes: runners as dark shapes, a white bib on each chest. */
    static BufferedImage fotoComPeitos(int[] numeros, Random sorte) {
        BufferedImage imagem = new BufferedImage(960, 640, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagem.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new java.awt.GradientPaint(0, 0, new Color(90, 140, 190), 0, 640, new Color(70, 90, 60)));
        g.fillRect(0, 0, 960, 640);
        for (int i = 0; i < numeros.length; i++) {
            int centro = 960 * (i + 1) / (numeros.length + 1);
            g.setColor(new Color(40 + sorte.nextInt(60), 30, 30 + sorte.nextInt(60)));
            g.fillRoundRect(centro - 90, 180, 180, 420, 60, 60);
            int alturaDoDigito = 46 + sorte.nextInt(20);
            String texto = Integer.toString(numeros[i]);
            int larguraDoTexto = (int) (texto.length() * alturaDoDigito * ESPACAMENTO);
            g.setColor(new Color(245, 245, 240));
            g.fillRect(centro - larguraDoTexto / 2 - 16, 300, larguraDoTexto + 32, alturaDoDigito + 32);
            g.setColor(new Color(20, 20, 25));
            desenhar(g, texto, centro - larguraDoTexto / 2, 316, alturaDoDigito);
        }
        g.dispose();
        return imagem;
    }

    private static void desenhar(Graphics2D g, String texto, int x, int y, int altura) {
        double escala = altura / Glifos.ALTURA;
        g.setStroke(new BasicStroke((float) (1.5 * escala), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < texto.length(); i++) {
            double inicio = x + i * altura * ESPACAMENTO;
            for (double[][] traco : Glifos.de(texto.charAt(i) - '0')) {
                Path2D caminho = new Path2D.Double();
                caminho.moveTo(inicio + traco[0][0] * escala, y + traco[0][1] * escala);
                for (int p = 1; p < traco.length; p++) {
                    caminho.lineTo(inicio + traco[p][0] * escala, y + traco[p][1] * escala);
                }
                g.draw(caminho);
            }
        }
    }

    static byte[] jpeg(BufferedImage imagem, float qualidade) throws IOException {
        ImageWriter escritor = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam parametros = escritor.getDefaultWriteParam();
        parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parametros.setCompressionQuality(qualidade);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try (var fluxo = ImageIO.createImageOutputStream(saida)) {
            escritor.setOutput(fluxo);
            escritor.write(null, new IIOImage(imagem, null, null), parametros);
        }
        escritor.dispose();
        return saida.toByteArray();
    }
}
