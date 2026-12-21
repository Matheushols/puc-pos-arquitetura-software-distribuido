package br.pucminas.largada.simuladores;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** The public API, called through the entrance like any client; it retries what the API says may be retried. */
final class Api {

    static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final int TENTATIVAS = 6;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String entrada;

    Api(String entrada) {
        this.entrada = entrada;
    }

    /** The race of the run: the one named in the Job, or the published race whose registrations open last. */
    java.util.UUID prova(java.util.UUID escolhida) throws IOException, InterruptedException {
        if (escolhida != null) {
            return escolhida;
        }
        JsonNode maisRecente = null;
        for (JsonNode prova : get("/api/provas")) {
            if (maisRecente == null || prova.path("aberturaInscricoes").asText().compareTo(maisRecente.path("aberturaInscricoes").asText()) > 0) {
                maisRecente = prova;
            }
        }
        if (maisRecente == null) {
            throw new IOException("Nenhuma prova publicada: rode scripts/agendar-abertura.sh antes");
        }
        return java.util.UUID.fromString(maisRecente.path("id").asText());
    }

    JsonNode get(String caminho) throws IOException, InterruptedException {
        return enviar(HttpRequest.newBuilder(URI.create(entrada + caminho)).GET(), null);
    }

    JsonNode post(String caminho, Object corpo, String chave) throws IOException, InterruptedException {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(entrada + caminho))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(corpo)));
        return enviar(pedido, chave);
    }

    private JsonNode enviar(HttpRequest.Builder pedido, String chave) throws IOException, InterruptedException {
        if (chave != null) {
            pedido.header("X-Chave", chave);
        }
        pedido.timeout(Duration.ofSeconds(30));
        for (int tentativa = 1; ; tentativa++) {
            HttpResponse<byte[]> resposta = http.send(pedido.build(), HttpResponse.BodyHandlers.ofByteArray());
            int status = resposta.statusCode();
            if (status < 300) {
                return resposta.body().length == 0 ? null : JSON.readTree(resposta.body());
            }
            if ((status < 500 && status != 429) || tentativa == TENTATIVAS) {
                throw new IOException("HTTP " + status + ": " + new String(resposta.body()));
            }
            Thread.sleep(Duration.ofSeconds(tentativa));
        }
    }
}
