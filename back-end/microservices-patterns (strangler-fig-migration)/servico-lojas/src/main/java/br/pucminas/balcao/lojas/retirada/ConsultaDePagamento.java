package br.pucminas.balcao.lojas.retirada;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** How much will be charged, asked while the customer is still at the counter (RN12). */
@Component
class ConsultaDePagamento {

    private static final Logger LOG = LoggerFactory.getLogger(ConsultaDePagamento.class);

    private final RestClient pagamentos;

    ConsultaDePagamento(@Value("${balcao.pagamentos-url}") String url) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(3));
        this.pagamentos = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    record Previa(BigDecimal valor, boolean descontoPendente) {
    }

    Optional<Previa> previa(UUID pedidoId, List<String> semReceita, String token) {
        try {
            return Optional.ofNullable(pagamentos.get()
                    .uri("/pagamentos/{pedido}/previa?semReceita={skus}", pedidoId, String.join(",", semReceita))
                    .headers(cabecalhos -> cabecalhos.setBearerAuth(token)).retrieve().body(Previa.class));
        } catch (RestClientException erro) {
            LOG.warn("Pagamentos não respondeu a prévia do pedido {}: {}", pedidoId, erro.getMessage());
            return Optional.empty();
        }
    }
}
