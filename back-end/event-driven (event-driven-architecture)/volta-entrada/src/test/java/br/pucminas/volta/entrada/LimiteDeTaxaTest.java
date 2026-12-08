package br.pucminas.volta.entrada;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** The per-key limit and the global webhook limit, with tiny limits so the test hits them. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"volta.entrada.limite-por-minuto=3", "volta.entrada.limite-webhooks-por-minuto=2"})
class LimiteDeTaxaTest {

    @Autowired
    WebTestClient cliente;

    @DynamicPropertySource
    static void servicos(DynamicPropertyRegistry registro) {
        for (String servico : new String[]{"compras", "antifraude", "cashback", "carteira", "engajamento", "notificacoes"}) {
            registro.add(servico.toUpperCase() + "_URL", () -> ServicosFalsos.url(servico));
        }
    }

    @Test
    void cadaChaveTemSeuLimite() {
        for (int i = 0; i < 3; i++) {
            cliente.get().uri("/api/v1/ranking/2026-12").header("X-Api-Key", "chave-app-local").exchange()
                    .expectStatus().isOk();
        }
        cliente.get().uri("/api/v1/ranking/2026-12").header("X-Api-Key", "chave-app-local").exchange()
                .expectStatus().isEqualTo(429)
                .expectHeader().valueEquals("Retry-After", "60");
        cliente.get().uri("/api/v1/ranking/2026-12").header("X-Api-Key", "chave-painel-local").exchange()
                .expectStatus().isOk();
    }

    @Test
    void osWebhooksDividemUmLimiteGlobal() {
        cliente.post().uri("/api/v1/lojas/a/webhook").exchange().expectStatus().isOk();
        cliente.post().uri("/api/v1/lojas/b/webhook").exchange().expectStatus().isOk();
        cliente.post().uri("/api/v1/pix/webhook").exchange().expectStatus().isEqualTo(429);
    }
}
