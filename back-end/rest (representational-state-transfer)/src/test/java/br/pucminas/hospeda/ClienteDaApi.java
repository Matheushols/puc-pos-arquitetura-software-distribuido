package br.pucminas.hospeda;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Calls the API over real HTTP, as the gateway would: with {@code X-Consumer-Username} already set for the
 * consumer. Each instance is one consumer.
 */
public final class ClienteDaApi {

    private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String base;
    private final String consumidor;

    public ClienteDaApi(int porta, String consumidor) {
        this.base = "http://localhost:" + porta;
        this.consumidor = consumidor;
    }

    public record Resposta(int status, HttpResponse<String> http) {

        public JsonNode json() {
            try {
                return JSON.readTree(http.body());
            } catch (IOException e) {
                throw new IllegalStateException("Resposta não é JSON: " + http.body(), e);
            }
        }

        public String cabecalho(String nome) {
            return http.headers().firstValue(nome).orElse(null);
        }

        public String corpo() {
            return http.body();
        }

        public String tipoDoProblema() {
            String type = json().path("type").asText();
            return type.substring(type.lastIndexOf('/') + 1);
        }
    }

    public Resposta get(String caminho, String... cabecalhos) {
        return enviar("GET", caminho, null, cabecalhos);
    }

    public Resposta post(String caminho, String corpo, String... cabecalhos) {
        return enviar("POST", caminho, corpo, cabecalhos);
    }

    /** POST with a fresh Idempotency-Key. */
    public Resposta postIdempotente(String caminho, String corpo) {
        return post(caminho, corpo, "Idempotency-Key", UUID.randomUUID().toString());
    }

    public Resposta patch(String caminho, String corpo, String... cabecalhos) {
        return enviar("PATCH", caminho, corpo, cabecalhos);
    }

    public Resposta delete(String caminho) {
        return enviar("DELETE", caminho, null);
    }

    public Resposta enviar(String metodo, String caminho, String corpo, String... cabecalhos) {
        Map<String, String> todos = new LinkedHashMap<>();
        if (consumidor != null) {
            todos.put("X-Consumer-Username", consumidor);
        }
        if (corpo != null) {
            todos.put("Content-Type", "application/json");
        }
        for (int i = 0; i < cabecalhos.length; i += 2) {
            todos.put(cabecalhos[i], cabecalhos[i + 1]);
        }
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(base + caminho))
                .method(metodo, corpo == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(corpo));
        todos.forEach(pedido::header);
        try {
            HttpResponse<String> resposta = HTTP.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
            return new Resposta(resposta.statusCode(), resposta);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
