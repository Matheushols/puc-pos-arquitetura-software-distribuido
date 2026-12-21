package br.pucminas.largada.pagamentos.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;

/** The payment provider. The entry id is the idempotency key: a retry never creates a second charge (section 11.3). */
@Component
public class GatewayDePagamento {

    private final RestClient http;

    GatewayDePagamento(RestClient.Builder construtor, @Value("${largada.gateway-pagamento-url}") String endereco) {
        HttpClient cliente = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(1)).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(Duration.ofSeconds(3));
        this.http = construtor.baseUrl(endereco).requestFactory(fabrica).build();
    }

    public record Cobranca(String id, String status, String qrCode) {

        public boolean paga() {
            return "PAGA".equals(status);
        }
    }

    record PedidoDeCobranca(BigDecimal valor, String meio, String referencia) {
    }

    public Cobranca cobrar(UUID inscricaoId, BigDecimal valor, String meio) {
        try {
            return http.post().uri("/cobrancas").header("Idempotency-Key", inscricaoId.toString())
                    .body(new PedidoDeCobranca(valor, meio, inscricaoId.toString())).retrieve().body(Cobranca.class);
        } catch (RestClientException erro) {
            throw new GatewayIndisponivelException(erro);
        }
    }

    public void estornar(String idExterno) {
        try {
            http.post().uri("/cobrancas/{id}/estorno", idExterno).header("Idempotency-Key", "estorno-" + idExterno)
                    .retrieve().toBodilessEntity();
        } catch (RestClientException erro) {
            throw new GatewayIndisponivelException(erro);
        }
    }
}
