package br.pucminas.volta.compras.api;

import br.pucminas.volta.compras.seguranca.AssinaturaDeWebhook;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.UUID;

/** A partner store in tests: signs its notices exactly as scripts/webhook.sh does. */
record Loja(TestRestTemplate http, UUID id, String segredo) {

    static final UUID PASSO_FIRME = UUID.fromString("10000000-0000-4000-8000-000000000001");
    static final String SEGREDO_PASSO_FIRME = "segredo-passo-firme-local";

    ResponseEntity<JsonNode> compraFeita(String pedido, UUID usuarioId, String valor) {
        return enviar("{\"tipo\":\"COMPRA_FEITA\",\"pedido\":\"%s\",\"usuarioId\":\"%s\",\"valor\":%s}"
                .formatted(pedido, usuarioId, valor));
    }

    ResponseEntity<JsonNode> confirmada(String pedido) {
        return enviar("{\"tipo\":\"CONFIRMADA\",\"pedido\":\"%s\"}".formatted(pedido));
    }

    ResponseEntity<JsonNode> cancelada(String pedido) {
        return enviar("{\"tipo\":\"CANCELADA\",\"pedido\":\"%s\",\"motivo\":\"Produto devolvido\"}".formatted(pedido));
    }

    ResponseEntity<JsonNode> enviar(String corpo) {
        return enviar(corpo, Instant.now().getEpochSecond(), segredo);
    }

    ResponseEntity<JsonNode> enviar(String corpo, long timestamp, String segredoUsado) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        cabecalhos.set(AssinaturaDeWebhook.CABECALHO_TIMESTAMP, String.valueOf(timestamp));
        cabecalhos.set(AssinaturaDeWebhook.CABECALHO_ASSINATURA, AssinaturaDeWebhook.assinar(segredoUsado, timestamp, corpo));
        return http.postForEntity("/api/v1/lojas/" + id + "/webhook", new HttpEntity<>(corpo, cabecalhos), JsonNode.class);
    }
}
