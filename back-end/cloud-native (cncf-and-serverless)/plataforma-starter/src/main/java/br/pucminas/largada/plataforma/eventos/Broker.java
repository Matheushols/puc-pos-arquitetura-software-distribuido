package br.pucminas.largada.plataforma.eventos;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;

/** Sends CloudEvents to the Knative broker, in binary mode: the attributes go in ce-* headers (section 7.3). */
public class Broker {

    private final HttpClient http;
    private final URI endereco;
    private final ObjectMapper json;
    private final Rastro rastro;

    public Broker(HttpClient http, String endereco, ObjectMapper json, Rastro rastro) {
        this.http = http;
        this.endereco = URI.create(endereco);
        this.json = json;
        this.rastro = rastro;
    }

    /** @param id the same id for the same fact, so that a repeated delivery is recognized downstream */
    public void enviar(String tipo, String fonte, String assunto, String id, Object dados) {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(endereco)
                .timeout(Duration.ofSeconds(5))
                .header("ce-specversion", "1.0")
                .header("ce-id", id)
                .header("ce-type", tipo)
                .header("ce-source", fonte)
                .header("ce-subject", assunto)
                .header("ce-time", Instant.now().toString())
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(corpo(dados)));
        rastro.injetar(pedido::header);
        try {
            HttpResponse<Void> resposta = http.send(pedido.build(), HttpResponse.BodyHandlers.discarding());
            if (resposta.statusCode() / 100 != 2) {
                throw new EventoNaoPublicadoException(tipo, new IllegalStateException("broker: " + resposta.statusCode()));
            }
        } catch (IOException erro) {
            throw new EventoNaoPublicadoException(tipo, erro);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new EventoNaoPublicadoException(tipo, erro);
        }
    }

    private byte[] corpo(Object dados) {
        try {
            return json.writeValueAsBytes(dados);
        } catch (JsonProcessingException erro) {
            throw new IllegalArgumentException(erro);
        }
    }
}
