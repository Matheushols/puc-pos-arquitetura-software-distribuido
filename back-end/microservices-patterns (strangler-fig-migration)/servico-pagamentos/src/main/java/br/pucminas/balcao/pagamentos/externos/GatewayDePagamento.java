package br.pucminas.balcao.pagamentos.externos;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Section 12.4: 5 seconds at most, and every request carries an idempotency key made of the order and the operation.
 * A new attempt after a timeout gets the answer of the first one, so nobody is charged twice.
 */
@Component
public class GatewayDePagamento {

    private final RestClient http;

    GatewayDePagamento(@Value("${balcao.gateway-pagamento-url}") String url) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    private record Autorizacao(String id) {
    }

    /** Empty when the card is refused. */
    public Optional<String> preAutorizar(UUID pedidoId, String cartao, BigDecimal valor) {
        try {
            Autorizacao autorizacao = http.post().uri("/pre-autorizacoes")
                    .header("Idempotency-Key", pedidoId + ":autorizacao")
                    .body(Map.of("pedidoId", pedidoId, "cartao", cartao, "valor", valor))
                    .retrieve().body(Autorizacao.class);
            return Optional.of(autorizacao.id());
        } catch (HttpClientErrorException erro) {
            if (erro.getStatusCode() == HttpStatus.PAYMENT_REQUIRED) {
                return Optional.empty();
            }
            throw erro;
        }
    }

    public void ajustar(UUID pedidoId, String transacao, BigDecimal valor) {
        enviar(pedidoId, transacao, "ajuste", "ajuste-" + valor, valor);
    }

    public void capturar(UUID pedidoId, String transacao, BigDecimal valor) {
        enviar(pedidoId, transacao, "captura", "captura", valor);
    }

    public void cancelar(UUID pedidoId, String transacao) {
        enviar(pedidoId, transacao, "cancelamento", "cancelamento", BigDecimal.ZERO);
    }

    public void estornar(UUID pedidoId, String transacao, BigDecimal valor) {
        enviar(pedidoId, transacao, "estorno", "estorno", valor);
    }

    private void enviar(UUID pedidoId, String transacao, String operacao, String chave, BigDecimal valor) {
        http.post().uri("/pre-autorizacoes/{id}/{operacao}", transacao, operacao)
                .header("Idempotency-Key", pedidoId + ":" + chave)
                .body(Map.of("valor", valor)).retrieve().toBodilessEntity();
    }
}
