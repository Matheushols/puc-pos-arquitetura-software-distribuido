package br.pucminas.pulso.entrada;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 17: a robot that books every spot is stopped by its key, and other keys are not affected. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "pulso.entrada.limite-por-minuto=3")
class LimiteDeTaxaTest {

    @Autowired
    private WebTestClient cliente;

    @DynamicPropertySource
    static void servicos(DynamicPropertyRegistry registro) {
        registro.add("AULAS_URL", ServicoFalso::url);
    }

    @Test
    @DisplayName("A quarta requisição no mesmo minuto recebe 429; outra chave continua passando")
    void limitePorChave() {
        for (int i = 0; i < 3; i++) {
            reservar("chave-app-local").expectStatus().isOk();
        }
        reservar("chave-app-local").expectStatus().isEqualTo(429)
                .expectHeader().valueEquals("Retry-After", "60")
                .expectBody().jsonPath("$.title").isEqualTo("Limite de requisições");
        reservar("chave-painel-local").expectStatus().isOk();
    }

    @Test
    @DisplayName("O balde se recarrega aos poucos ao longo do minuto")
    void recarga() {
        LimiteDeTaxaFilter.Balde balde = new LimiteDeTaxaFilter.Balde(60, 0);
        for (int i = 0; i < 60; i++) {
            assertThat(balde.consumir(0)).isTrue();
        }
        assertThat(balde.consumir(500)).isFalse();
        assertThat(balde.consumir(1_000)).isTrue();
    }

    private WebTestClient.ResponseSpec reservar(String chave) {
        return cliente.post().uri("/api/v1/aulas/1/reservas").header("X-Api-Key", chave).exchange();
    }
}
