package br.pucminas.volta.mensageria.entrega;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.JsonEventos;
import br.pucminas.volta.mensageria.MensageriaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * POSTs an event to {@code <subscriber>/interno/eventos} for every subscriber of its topic, one after the other, and
 * waits for each answer. A failure is logged and the next subscriber is still called: there is no retry and no DLQ.
 */
@Component
public class EntregaDireta {

    public static final String CAMINHO = "/interno/eventos";
    private static final Logger LOG = LoggerFactory.getLogger(EntregaDireta.class);

    private final Map<String, List<String>> assinantes;
    private final Duration espera;
    private final HttpClient http;

    public EntregaDireta(MensageriaProperties propriedades) {
        this.assinantes = propriedades.assinantes();
        this.espera = propriedades.entrega().espera();
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(propriedades.entrega().esperaConexao())
                .build();
    }

    public void entregar(Envelope<?> envelope) {
        String corpo = JsonEventos.escrever(envelope);
        for (String assinante : assinantes.getOrDefault(envelope.topico().nome(), List.of())) {
            enviar(assinante, envelope, corpo);
        }
    }

    private void enviar(String assinante, Envelope<?> envelope, String corpo) {
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(assinante + CAMINHO))
                .timeout(espera)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() >= 300) {
                LOG.warn("{} {} recusado por {}: HTTP {} {}", envelope.tipo(), envelope.eventoId(), assinante,
                        resposta.statusCode(), resposta.body());
            }
        } catch (IOException e) {
            LOG.warn("{} {} perdido: {} indisponível ({}).", envelope.tipo(), envelope.eventoId(), assinante,
                    e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
