package br.pucminas.largada.pagamentos;

import br.pucminas.largada.pagamentos.gateway.AssinaturaDoWebhook;
import br.pucminas.largada.plataforma.eventos.Eventos;
import br.pucminas.largada.plataforma.teste.Infraestrutura;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import io.nats.client.Connection;
import io.nats.client.Nats;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PagamentosIT {

    private static final Set<String> ESTORNADAS = ConcurrentHashMap.newKeySet();
    private static final HttpServer GATEWAY = gatewaySimulado();

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrar(registro);
        registro.add("largada.gateway-pagamento-url", () -> "http://localhost:" + GATEWAY.getAddress().getPort());
        registro.add("largada.webhook-segredo", () -> "segredo-do-webhook");
    }

    @AfterAll
    static void pararGateway() {
        GATEWAY.stop(0);
    }

    @LocalServerPort
    int porta;
    @Autowired
    AssinaturaDoWebhook assinatura;
    @Autowired
    Eventos eventos;

    @Test
    void a_mesma_inscricao_recebe_sempre_a_mesma_cobranca() {
        UUID inscricao = UUID.randomUUID();

        JsonNode primeira = cobrar(inscricao, "PIX");
        JsonNode segunda = cobrar(inscricao, "PIX");

        assertThat(segunda.path("idExterno").asText()).isEqualTo(primeira.path("idExterno").asText()).isEqualTo("cob-" + inscricao);
        assertThat(primeira.path("status").asText()).isEqualTo("PENDENTE");
        assertThat(primeira.path("qrCode").asText()).isNotBlank();
    }

    @Test
    void cartao_aprovado_na_hora_confirma_o_pagamento() throws Exception {
        UUID inscricao = UUID.randomUUID();

        assertThat(cobrar(inscricao, "CARTAO").path("status").asText()).isEqualTo("PAGO");
        assertThat(ultimaConfirmacao()).contains(inscricao.toString());
    }

    @Test
    void webhook_sem_assinatura_valida_e_recusado() {
        UUID inscricao = UUID.randomUUID();
        cobrar(inscricao, "PIX");
        String corpo = "{\"idExterno\":\"cob-" + inscricao + "\",\"status\":\"PAGA\"}";

        assertThat(webhook(corpo, null).getStatusCode().value()).isEqualTo(401);
        assertThat(webhook(corpo, "00ff").getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void webhook_assinado_confirma_e_publica_o_evento() throws Exception {
        UUID inscricao = UUID.randomUUID();
        cobrar(inscricao, "PIX");
        String corpo = "{\"idExterno\":\"cob-" + inscricao + "\",\"status\":\"PAGA\"}";

        var resposta = webhook(corpo, assinatura.assinar(corpo.getBytes(StandardCharsets.UTF_8)));

        assertThat(resposta.getStatusCode().value()).isEqualTo(204);
        assertThat(ultimaConfirmacao()).contains(inscricao.toString());
        String desconhecida = "{\"idExterno\":\"cob-nao-existe\",\"status\":\"PAGA\"}";
        assertThat(webhook(desconhecida, assinatura.assinar(desconhecida.getBytes(StandardCharsets.UTF_8)))
                .getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void estorno_solicitado_devolve_o_dinheiro_no_gateway() {
        UUID inscricao = UUID.randomUUID();
        cobrar(inscricao, "CARTAO");

        eventos.publicar("eventos.inscricao.estorno-solicitado", "estorno-solicitado-" + inscricao,
                Map.of("inscricaoId", inscricao, "motivo", "cancelamento"));

        await().atMost(Duration.ofSeconds(20)).until(() -> ESTORNADAS.contains("cob-" + inscricao));
    }

    private JsonNode cobrar(UUID inscricao, String meio) {
        return api().post().uri("/interno/cobrancas").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("inscricaoId", inscricao, "valor", 120, "meio", meio)).retrieve().body(JsonNode.class);
    }

    private ResponseEntity<String> webhook(String corpo, String assinado) {
        var pedido = api().post().uri("/api/pagamentos/webhooks").contentType(MediaType.APPLICATION_JSON).body(corpo);
        if (assinado != null) {
            pedido.header("X-Assinatura", assinado);
        }
        return pedido.retrieve().toEntity(String.class);
    }

    private String ultimaConfirmacao() throws Exception {
        try (Connection conexao = Nats.connect(Infraestrutura.natsUrl())) {
            return new String(conexao.jetStreamManagement().getLastMessage("EVENTOS", "eventos.pagamento.confirmado").getData(),
                    StandardCharsets.UTF_8);
        }
    }

    private RestClient api() {
        return RestClient.builder().baseUrl("http://localhost:" + porta)
                .defaultStatusHandler(HttpStatusCode::isError, (pedido, resposta) -> { }).build();
    }

    /** The same rules as the WireMock of the cluster: Pix waits, card is paid at once, the key is the charge id. */
    private static HttpServer gatewaySimulado() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/cobrancas", troca -> {
                String caminho = troca.getRequestURI().getPath();
                String corpoDoPedido = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String resposta;
                if (caminho.endsWith("/estorno")) {
                    ESTORNADAS.add(caminho.split("/")[2]);
                    resposta = "{\"status\":\"ESTORNADA\"}";
                } else {
                    String chave = troca.getRequestHeaders().getFirst("Idempotency-Key");
                    boolean cartao = corpoDoPedido.contains("CARTAO");
                    resposta = "{\"id\":\"cob-" + chave + "\",\"status\":\"" + (cartao ? "PAGA" : "PENDENTE")
                            + "\",\"qrCode\":" + (cartao ? "null" : "\"00020126pix\"") + "}";
                }
                byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(caminho.endsWith("/estorno") ? 200 : 201, bytes.length);
                troca.getResponseBody().write(bytes);
                troca.close();
            });
            servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            servidor.start();
            return servidor;
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }
}
