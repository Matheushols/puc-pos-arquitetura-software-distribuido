package br.pucminas.balcao.monolito;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.util.Map;

/** Section 12.4: no breaker and no bulkhead, only the 3 second limit that keeps the till from freezing. */
@Component
class PbmDoCaixa {

    private static final Logger LOG = LoggerFactory.getLogger(PbmDoCaixa.class);

    private final RestClient http;

    PbmDoCaixa(@Value("${balcao.pbm-url}") String url, @Value("${balcao.pbm-tempo-limite}") long tempoLimite) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofMillis(tempoLimite));
        this.http = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    BigDecimal desconto(String cpf, String ean) {
        try {
            JsonNode resposta = http.post().uri("/elegibilidades")
                    .body(Map.of("cpf", cpf, "skus", List.of(ean))).retrieve().body(JsonNode.class);
            for (JsonNode item : resposta.path("descontos")) {
                if (ean.equals(item.path("sku").asText())) {
                    return item.path("percentual").decimalValue();
                }
            }
        } catch (RestClientException erro) {
            LOG.warn("PBM sem resposta no caixa: venda segue sem desconto.");
        }
        return BigDecimal.ZERO;
    }
}
