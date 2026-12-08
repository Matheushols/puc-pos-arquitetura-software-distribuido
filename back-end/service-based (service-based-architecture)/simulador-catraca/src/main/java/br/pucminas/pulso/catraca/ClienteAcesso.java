package br.pucminas.pulso.catraca;

import com.fasterxml.jackson.databind.DeserializationFeature;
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
import java.util.List;
import java.util.Map;

/** Talks to the Acesso service through the entry API, with the key bound to this turnstile. */
public class ClienteAcesso {

    /** RN13. */
    static final Duration TEMPO_LIMITE = Duration.ofSeconds(1);

    private final URI base;
    private final String chave;
    private final String catraca;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TEMPO_LIMITE).build();
    private final ObjectMapper json = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    public ClienteAcesso(URI base, String chave, String catraca) {
        this.base = base;
        this.chave = chave;
        this.catraca = catraca;
    }

    public Decisao verificar(String carteirinha) throws AcessoIndisponivelException {
        String corpo = enviar(pedido("/api/v1/acesso/verificacoes")
                .POST(corpo(Map.of("carteirinha", carteirinha, "catraca", catraca))), "verificar a entrada");
        JsonNode resposta;
        try {
            resposta = json.readTree(corpo);
        } catch (IOException e) {
            throw new AcessoIndisponivelException("Resposta ilegível do Acesso", e);
        }
        return new Decisao(resposta.path("liberar").asBoolean(), texto(resposta, "motivo"),
                texto(resposta, "mensagemVisor"), Modo.ONLINE);
    }

    public ListaLocal baixarLista() throws AcessoIndisponivelException {
        String corpo = enviar(pedido("/api/v1/acesso/catracas/" + catraca + "/lista-local").GET(), "baixar a lista local");
        try {
            return json.readValue(corpo, ListaLocal.class);
        } catch (IOException e) {
            throw new AcessoIndisponivelException("Lista local ilegível", e);
        }
    }

    public void enviarPassagens(List<PassagemGuardada> passagens) throws AcessoIndisponivelException {
        enviar(pedido("/api/v1/acesso/catracas/" + catraca + "/passagens-offline").POST(corpo(passagens)),
                "enviar as passagens guardadas");
    }

    private HttpRequest.Builder pedido(String caminho) {
        return HttpRequest.newBuilder(base.resolve(caminho))
                .timeout(TEMPO_LIMITE)
                .header("X-Api-Key", chave)
                .header("Content-Type", "application/json");
    }

    private HttpRequest.BodyPublisher corpo(Object valor) {
        try {
            return HttpRequest.BodyPublishers.ofString(json.writeValueAsString(valor));
        } catch (IOException e) {
            throw new IllegalArgumentException(e);
        }
    }

    /** Timeouts, connection errors and 5xx answers all mean "decide by yourself". */
    private String enviar(HttpRequest.Builder pedido, String operacao) throws AcessoIndisponivelException {
        try {
            HttpResponse<String> resposta = http.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() >= 300) {
                throw new AcessoIndisponivelException(
                        "Falha ao %s: HTTP %d".formatted(operacao, resposta.statusCode()), null);
            }
            return resposta.body();
        } catch (IOException e) {
            throw new AcessoIndisponivelException("Sem resposta ao " + operacao, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AcessoIndisponivelException("Interrompido ao " + operacao, e);
        }
    }

    private static String texto(JsonNode no, String campo) {
        return no.hasNonNull(campo) ? no.get(campo).asText() : null;
    }
}
