package br.pucminas.balcao.pagamentos.externos;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The second chance of RN12. Descontos may spend 2 seconds on the PBM, so the limit here is a little longer. */
@Component
public class ConsultaDeDescontos {

    private static final Logger LOG = LoggerFactory.getLogger(ConsultaDeDescontos.class);

    private final RestClient descontos;

    ConsultaDeDescontos(@Value("${balcao.descontos-url}") String url) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofMillis(2_500));
        this.descontos = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    /** The percentage of each product, or empty while the PBM is still out. */
    public Optional<Map<String, BigDecimal>> consultar(String clienteRef, List<String> skus) {
        try {
            JsonNode resposta = descontos.get()
                    .uri("/descontos?cliente={cliente}&skus={skus}", clienteRef, String.join(",", skus))
                    .retrieve().body(JsonNode.class);
            if (resposta == null || resposta.path("descontoPendente").asBoolean(true)) {
                return Optional.empty();
            }
            Map<String, BigDecimal> percentuais = new HashMap<>();
            resposta.path("descontos").forEach(d ->
                    percentuais.put(d.required("sku").asText(), d.required("percentual").decimalValue()));
            return Optional.of(percentuais);
        } catch (RestClientException | IllegalArgumentException erro) {
            LOG.warn("Descontos não respondeu: {}", erro.getMessage());
            return Optional.empty();
        }
    }
}
