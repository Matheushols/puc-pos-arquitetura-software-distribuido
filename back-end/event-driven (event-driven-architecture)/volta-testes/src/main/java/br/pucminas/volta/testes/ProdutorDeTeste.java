package br.pucminas.volta.testes;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.JsonEventos;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/**
 * Delivers events to the service under test as another service would: {@code POST /interno/eventos}, waiting for
 * the answer. The port is the one of the last web server started in this JVM (registered in spring.factories).
 */
public final class ProdutorDeTeste implements AutoCloseable {

    private static volatile int porta;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    public ProdutorDeTeste(InfraVolta infra) {
        // Kept for symmetry with the other helpers: the address is only known once the service is up.
    }

    /** @return the HTTP status the service answered: 204, or the error of a delivery that failed */
    public int publicar(Envelope<?> envelope) {
        return publicarTexto(JsonEventos.escrever(envelope));
    }

    /** Any text, valid or not: used to deliver broken messages (T25). */
    public int publicarTexto(String texto) {
        HttpRequest pedido = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/interno/eventos"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(texto, StandardCharsets.UTF_8))
                .build();
        try {
            return http.send(pedido, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        http.close();
    }

    /** Remembers the port of the service under test. */
    public static final class Porta implements ApplicationListener<WebServerInitializedEvent> {

        @Override
        public void onApplicationEvent(WebServerInitializedEvent evento) {
            if (!"management".equals(evento.getApplicationContext().getServerNamespace())) {
                porta = evento.getWebServer().getPort();
            }
        }
    }
}
