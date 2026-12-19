package br.pucminas.martelo.simulador;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Keycloak and the REST API. Test users have the password equal to the login. */
final class ApiMartelo {

    static final ObjectMapper JSON = new ObjectMapper();
    private static final Duration FOLGA = Duration.ofSeconds(60);

    private final HttpClient http;
    private final Configuracao configuracao;
    private final Map<String, Login> logins = new ConcurrentHashMap<>();

    ApiMartelo(HttpClient http, Configuracao configuracao) {
        this.http = http;
        this.configuracao = configuracao;
    }

    private record Login(String token, Instant renovarEm) {

        boolean vencendo() {
            return Instant.now().isAfter(renovarEm);
        }
    }

    /** Everybody who shares a user shares the login, renewed one minute before it runs out. */
    String token(String usuario) {
        return logins.compute(usuario, (nome, atual) ->
                atual == null || atual.vencendo() ? entrar(nome) : atual).token();
    }

    private Login entrar(String usuario) {
        String formulario = "grant_type=password&client_id=martelo-app&username=" + usuario + "&password=" + usuario;
        JsonNode resposta = enviar(HttpRequest.newBuilder(
                URI.create(configuracao.keycloak() + "/protocol/openid-connect/token"))
                .header("content-type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulario)));
        return new Login(resposta.path("access_token").asText(),
                Instant.now().plusSeconds(resposta.path("expires_in").asLong()).minus(FOLGA));
    }

    String tiquete(String usuario) {
        return postar("/api/tiquetes-ws", usuario, Map.of()).path("ticket").asText();
    }

    JsonNode postar(String caminho, String usuario, Object corpo) {
        return enviar(pedido(caminho, usuario).POST(corpo(corpo)));
    }

    JsonNode alterar(String caminho, String usuario, Object corpo) {
        return enviar(pedido(caminho, usuario).PUT(corpo(corpo)));
    }

    JsonNode ler(String caminho, String usuario) {
        return enviar(pedido(caminho, usuario).GET());
    }

    private HttpRequest.Builder pedido(String caminho, String usuario) {
        return HttpRequest.newBuilder(URI.create(configuracao.api() + caminho))
                .header("content-type", "application/json").header("authorization", "Bearer " + token(usuario));
    }

    private static HttpRequest.BodyPublisher corpo(Object corpo) {
        return HttpRequest.BodyPublishers.ofString(JSON.valueToTree(corpo).toString());
    }

    private JsonNode enviar(HttpRequest.Builder pedido) {
        try {
            HttpResponse<String> resposta = http.send(pedido.timeout(Duration.ofSeconds(15)).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() >= 300) {
                throw new IllegalStateException(resposta.request().uri().getPath() + " respondeu "
                        + resposta.statusCode() + ": " + resposta.body());
            }
            return resposta.body().isBlank() ? JSON.createObjectNode() : JSON.readTree(resposta.body());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
