package br.pucminas.volta.entrada;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;

/** Section 15 through the entry API: routing, keys and a service that is down. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"volta.entrada.limite-por-minuto=1000", "volta.entrada.limite-webhooks-por-minuto=1000"})
class EntradaTest {

    private static final String APP = "chave-app-local";
    private static final String PAINEL = "chave-painel-local";

    @Autowired
    WebTestClient cliente;

    @DynamicPropertySource
    static void servicos(DynamicPropertyRegistry registro) {
        for (String servico : new String[]{"compras", "antifraude", "cashback", "carteira", "engajamento"}) {
            registro.add(servico.toUpperCase() + "_URL", () -> ServicosFalsos.url(servico));
        }
        registro.add("NOTIFICACOES_URL", () -> "http://localhost:" + portaLivre());
    }

    @ParameterizedTest(name = "{0} {1} -> {2} {3}")
    @CsvSource({
            "GET,  /api/v1/usuarios/u-1/compras,       compras,     /api/v1/usuarios/u-1/compras",
            "GET,  /api/v1/usuarios/u-1/cashbacks,     cashback,    /api/v1/usuarios/u-1/cashbacks",
            "GET,  /api/v1/usuarios/u-1/nivel,         engajamento, /api/v1/usuarios/u-1/nivel",
            "GET,  /api/v1/usuarios/u-1/saldo,         carteira,    /api/v1/usuarios/u-1/saldo",
            "GET,  /api/v1/usuarios/u-1/extrato,       carteira,    /api/v1/usuarios/u-1/extrato",
            "POST, /api/v1/usuarios/u-1/saques,        carteira,    /api/v1/usuarios/u-1/saques",
            "POST, /api/v1/usuarios,                   carteira,    /api/v1/usuarios",
            "GET,  /api/v1/ranking/2026-12,            engajamento, /api/v1/ranking/2026-12"})
    void oAppChegaAoServicoCertoSemLevarAChave(String metodo, String caminho, String servico, String recebido) {
        cliente.method(org.springframework.http.HttpMethod.valueOf(metodo)).uri(caminho).header("X-Api-Key", APP)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.servico").isEqualTo(servico)
                .jsonPath("$.caminho").isEqualTo(recebido)
                .jsonPath("$.chave").isEqualTo("null");
    }

    @ParameterizedTest(name = "{0} -> {1} {2}")
    @CsvSource({
            "/api/v1/fraude/analises,                 antifraude, /api/v1/fraude/analises",
            "/api/v1/lojas,                           compras,    /api/v1/lojas",
            "/api/v1/admin/cashback/dlq/compras,      cashback,   /api/v1/admin/dlq/compras",
            "/api/v1/admin/carteira/dlq/cashback,     carteira,   /api/v1/admin/dlq/cashback"})
    void oPainelChegaAFraudeLojasEDlqDeCadaServico(String caminho, String servico, String recebido) {
        cliente.get().uri(caminho).header("X-Api-Key", PAINEL).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.servico").isEqualTo(servico)
                .jsonPath("$.caminho").isEqualTo(recebido);
    }

    @Test
    void semChaveE401() {
        cliente.get().uri("/api/v1/usuarios/u-1/saldo").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.title").isEqualTo("Não autenticado");
    }

    @Test
    void oAppNaoChegaAFraudeNemADlq() {
        cliente.get().uri("/api/v1/fraude/analises").header("X-Api-Key", APP).exchange().expectStatus().isForbidden();
        cliente.get().uri("/api/v1/admin/compras/dlq/compras").header("X-Api-Key", APP).exchange()
                .expectStatus().isForbidden();
        cliente.post().uri("/api/v1/lojas").header("X-Api-Key", APP).exchange().expectStatus().isForbidden();
    }

    @Test
    void webhooksSaoPublicosPorqueOServicoConfereOHmac() {
        cliente.post().uri("/api/v1/lojas/10000000-0000-4000-8000-000000000001/webhook").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.servico").isEqualTo("compras");
        cliente.post().uri("/api/v1/pix/webhook").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.servico").isEqualTo("carteira");
        cliente.get().uri("/api/v1/lojas/10000000-0000-4000-8000-000000000001").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void servicoForaDoArDa503SoNasRotasDele() {
        cliente.get().uri("/api/v1/usuarios/u-1/notificacoes").header("X-Api-Key", APP).exchange()
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.title").isEqualTo("Serviço indisponível");
        cliente.get().uri("/api/v1/usuarios/u-1/saldo").header("X-Api-Key", APP).exchange().expectStatus().isOk();
    }

    @Test
    void documentacaoDosServicosEPublica() {
        cliente.get().uri("/documentacao/carteira").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.caminho").isEqualTo("/v3/api-docs")
                .jsonPath("$.servers[0].url").isEqualTo("/")
                .jsonPath("$.components.securitySchemes.chave.name").isEqualTo("X-Api-Key")
                .jsonPath("$.security[0].chave").isArray();
    }

    @Test
    void aDocumentacaoMostraOsCaminhosDaEntradaEWebhooksSemChave() {
        String documento = """
                {"servers":[{"url":"http://compras:8080"}],"paths":{
                  "/api/v1/admin/dlq/{topico}":{"get":{}},
                  "/api/v1/lojas/{lojaId}/webhook":{"post":{}},
                  "/api/v1/lojas":{"get":{}}}}""";

        String ajustado = new DocumentacaoDaEntradaGatewayFilterFactory(null).ajustar(documento, "compras");

        org.assertj.core.api.Assertions.assertThat(ajustado)
                .contains("\"/api/v1/admin/compras/dlq/{topico}\"")
                .doesNotContain("compras:8080")
                .contains("\"/api/v1/lojas/{lojaId}/webhook\":{\"post\":{\"security\":[]}}")
                .contains("\"/api/v1/lojas\":{\"get\":{}}");
    }

    private static int portaLivre() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
