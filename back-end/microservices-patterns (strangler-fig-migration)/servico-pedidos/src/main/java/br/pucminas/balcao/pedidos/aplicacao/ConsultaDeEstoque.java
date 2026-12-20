package br.pucminas.balcao.pedidos.aplicacao;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

/**
 * The courtesy check of section 19, before the order is created. It only avoids orders that would fail right away:
 * the reservation is what counts, so without an answer from Estoque the order goes on.
 */
@Component
public class ConsultaDeEstoque {

    private static final Logger LOG = LoggerFactory.getLogger(ConsultaDeEstoque.class);

    private final RestClient estoque;

    ConsultaDeEstoque(@Value("${balcao.estoque-url}") String url) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofMillis(800));
        this.estoque = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    /** The nearby stores that have the quantity, when the chosen one does not. */
    public Optional<JsonNode> lojasProximasSeFaltar(String sku, int lojaId, int quantidade) {
        try {
            JsonNode resposta = estoque.get().uri("/api/disponibilidade/{sku}?lojaId={loja}", sku, lojaId)
                    .retrieve().body(JsonNode.class);
            if (resposta == null || resposta.path("consulteALoja").asBoolean()) {
                return Optional.empty();
            }
            JsonNode lojas = resposta.path("lojas");
            for (JsonNode loja : lojas) {
                if (loja.path("lojaId").asInt() == lojaId && loja.path("disponivel").asInt() >= quantidade) {
                    return Optional.empty();
                }
            }
            return Optional.of(lojas);
        } catch (RestClientException erro) {
            LOG.warn("Estoque não respondeu: o pedido segue e a reserva decide.");
            return Optional.empty();
        }
    }
}
