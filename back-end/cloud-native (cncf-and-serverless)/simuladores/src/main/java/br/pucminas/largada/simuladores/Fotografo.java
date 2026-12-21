package br.pucminas.largada.simuladores;

import br.pucminas.largada.numeronafoto.ocr.Glifos;
import com.fasterxml.jackson.databind.JsonNode;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

/**
 * Section 18.6: the photographers send the photos of the day. Each photo has one to three runners, and goes
 * straight to the storage by the signed address; the service only confirms.
 */
final class Fotografo {

    private static final int LOTE = 200;
    /** Distance between digits, in digit heights: printed bibs leave a gap, so the digits never touch. */
    static final double ESPACAMENTO = 0.85;
    private static final int ENVIOS_SIMULTANEOS = 32;

    private final Ambiente ambiente;
    private final Api api;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    Fotografo(Ambiente ambiente) {
        this.ambiente = ambiente;
        this.api = new Api(ambiente.entrada());
    }

    void fotografar() throws Exception {
        UUID provaId = api.prova(ambiente.provaId());
        JsonNode prova = api.get("/api/provas/" + provaId);
        List<Integer> numeros = Tapetes.numeros(prova.path("categorias"), ambiente.corredores());
        Semaphore vagas = new Semaphore(ENVIOS_SIMULTANEOS);
        long inicio = System.nanoTime();
        int enviadas = 0;
        try (ExecutorService envio = Executors.newVirtualThreadPerTaskExecutor()) {
            while (enviadas < ambiente.fotos()) {
                int quantas = Math.min(LOTE, ambiente.fotos() - enviadas);
                JsonNode lote = api.post("/api/fotos/lotes", Map.of("provaId", provaId, "quantidade", quantas),
                        ambiente.chaveFotografo());
                List<Future<UUID>> envios = new ArrayList<>();
                int semente = enviadas;
                int i = 0;
                for (JsonNode foto : lote) {
                    Random sorte = new Random(semente + i++);
                    envios.add(envio.submit(() -> {
                        vagas.acquire();
                        try {
                            enviar(foto.path("url").asText(), foto(numeros, sorte));
                            return UUID.fromString(foto.path("id").asText());
                        } finally {
                            vagas.release();
                        }
                    }));
                }
                List<UUID> ids = new ArrayList<>();
                for (Future<UUID> enviado : envios) {
                    ids.add(enviado.get());
                }
                api.post("/api/fotos/confirmacoes", Map.of("ids", ids), ambiente.chaveFotografo());
                enviadas += quantas;
                System.out.printf("%d fotos enviadas (%.0f s)%n", enviadas, (System.nanoTime() - inicio) / 1e9);
            }
        }
    }

    /**
     * The signed address carries the public host. Inside the cluster the storage is reached directly, keeping that
     * host in the header, because it is part of the signature.
     */
    private void enviar(String assinada, byte[] jpeg) throws IOException, InterruptedException {
        URI publica = URI.create(assinada);
        URI interna = URI.create(ambiente.s3Interno() + publica.getRawPath() + "?" + publica.getRawQuery());
        HttpRequest pedido = HttpRequest.newBuilder(interna).header("Host", publica.getAuthority())
                .header("Content-Type", "image/jpeg").timeout(Duration.ofSeconds(60))
                .PUT(HttpRequest.BodyPublishers.ofByteArray(jpeg)).build();
        for (int tentativa = 1; ; tentativa++) {
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() < 300) {
                return;
            }
            if (tentativa == 4) {
                throw new IOException("PUT " + resposta.statusCode() + ": " + resposta.body());
            }
            Thread.sleep(Duration.ofSeconds(tentativa));
        }
    }

    static byte[] foto(List<Integer> numeros, Random sorte) throws IOException {
        int[] escolhidos = new int[1 + sorte.nextInt(3)];
        for (int i = 0; i < escolhidos.length; i++) {
            escolhidos[i] = numeros.get(sorte.nextInt(numeros.size()));
        }
        return jpeg(desenhar(escolhidos, sorte));
    }

    /** Runners as dark shapes on a park background, each with a white bib on the chest. */
    static BufferedImage desenhar(int[] numeros, Random sorte) {
        BufferedImage imagem = new BufferedImage(960, 640, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagem.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(90 + sorte.nextInt(40), 140, 190), 0, 640, new Color(70, 90 + sorte.nextInt(30), 60)));
        g.fillRect(0, 0, 960, 640);
        for (int i = 0; i < numeros.length; i++) {
            int centro = 960 * (i + 1) / (numeros.length + 1);
            g.setColor(new Color(40 + sorte.nextInt(60), 30, 30 + sorte.nextInt(60)));
            g.fillRoundRect(centro - 90, 180, 180, 420, 60, 60);
            int altura = 46 + sorte.nextInt(20);
            String texto = Integer.toString(numeros[i]);
            int largura = (int) (texto.length() * altura * ESPACAMENTO);
            g.setColor(new Color(245, 245, 240));
            g.fillRect(centro - largura / 2 - 16, 300, largura + 32, altura + 32);
            g.setColor(new Color(20, 20, 25));
            numero(g, texto, centro - largura / 2, 316, altura);
        }
        g.dispose();
        return imagem;
    }

    private static void numero(Graphics2D g, String texto, int x, int y, int altura) {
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

    private static byte[] jpeg(BufferedImage imagem) throws IOException {
        ImageWriter escritor = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam parametros = escritor.getDefaultWriteParam();
        parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parametros.setCompressionQuality(0.85f);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try (var fluxo = ImageIO.createImageOutputStream(saida)) {
            escritor.setOutput(fluxo);
            escritor.write(null, new IIOImage(imagem, null, null), parametros);
        }
        escritor.dispose();
        return saida.toByteArray();
    }
}
