package br.pucminas.volta.compras.api;

import br.pucminas.volta.testes.InfraVolta;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 11.1: per-store limit counted in Redis; without Redis, no per-store limit (no error either). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "volta.compras.limite-webhooks-por-minuto=3")
class LimiteDeWebhooksTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();

    @Autowired
    TestRestTemplate http;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_compras", "svc_compras");
    }

    @Test
    void acimaDoLimiteDaLojaNoMinutoDa429ComRetryAfter() {
        Loja loja = novaLoja();
        for (int i = 0; i < 3; i++) {
            assertThat(loja.compraFeita("L-" + i, UUID.randomUUID(), "10.00").getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        }

        ResponseEntity<JsonNode> excedente = loja.compraFeita("L-4", UUID.randomUUID(), "10.00");

        if (excedente.getStatusCode() == HttpStatus.ACCEPTED) {
            // The minute turned between the requests: the fourth one opened a new counter.
            excedente = loja.compraFeita("L-5", UUID.randomUUID(), "10.00");
            excedente = excedente.getStatusCode() == HttpStatus.ACCEPTED
                    ? loja.compraFeita("L-6", UUID.randomUUID(), "10.00") : excedente;
            excedente = excedente.getStatusCode() == HttpStatus.ACCEPTED
                    ? loja.compraFeita("L-7", UUID.randomUUID(), "10.00") : excedente;
        }
        assertThat(excedente.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(excedente.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotBlank();
    }

    @Test
    void semRedisOLimiteDaLojaFicaSuspensoEOWebhookSegueAceito() {
        Loja loja = novaLoja();
        INFRA.pausarRedis();
        try {
            for (int i = 0; i < 5; i++) {
                assertThat(loja.compraFeita("SR-" + i, UUID.randomUUID(), "10.00").getStatusCode())
                        .isEqualTo(HttpStatus.ACCEPTED);
            }
        } finally {
            INFRA.retomarRedis();
        }
    }

    private Loja novaLoja() {
        JsonNode criada = http.postForObject("/api/v1/lojas", Map.of("nome", "Loja " + UUID.randomUUID(),
                "percentual", 5, "teto", 20), JsonNode.class);
        return new Loja(http, UUID.fromString(criada.get("id").asText()), criada.get("segredoWebhook").asText());
    }
}
