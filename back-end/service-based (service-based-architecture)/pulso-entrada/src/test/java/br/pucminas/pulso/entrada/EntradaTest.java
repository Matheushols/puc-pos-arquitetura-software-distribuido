package br.pucminas.pulso.entrada;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;

/** Section 14.1 and 17: routing, API keys, identity headers and internal routes. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "pulso.entrada.limite-por-minuto=1000")
class EntradaTest {

    /** A port that was free a moment ago: nothing listens there, so the Financeiro "is down". */
    private static final String FORA_DO_AR = "http://localhost:" + portaLivre();

    @Autowired
    private WebTestClient cliente;

    @DynamicPropertySource
    static void servicos(DynamicPropertyRegistry registro) {
        registro.add("MATRICULAS_URL", ServicoFalso::url);
        registro.add("AULAS_URL", ServicoFalso::url);
        registro.add("ACESSO_URL", ServicoFalso::url);
        registro.add("FINANCEIRO_URL", () -> FORA_DO_AR);
    }

    private static int portaLivre() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    @DisplayName("Sem chave de API a resposta é 401 em Problem Details")
    void semChave() {
        cliente.get().uri("/api/v1/aulas?unidadeId=1&data=2026-12-12").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.title").isEqualTo("Não autenticado");
    }

    @Test
    @DisplayName("O app chega ao Aulas; a chave não segue adiante e a identidade vem da entrada")
    void appRoteadoParaAulas() {
        cliente.get().uri("/api/v1/aulas").header("X-Api-Key", "chave-app-local")
                .header("X-Pulso-Cliente", "PAINEL").header("X-Pulso-Catraca", "SAV-01").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.caminho").isEqualTo("/api/v1/aulas")
                .jsonPath("$.cliente").isEqualTo("APP")
                .jsonPath("$.catraca").isEqualTo("null")
                .jsonPath("$.chave").isEqualTo("null");
    }

    @Test
    @DisplayName("A chave da catraca carrega o identificador da catraca")
    void catracaIdentificada() {
        cliente.post().uri("/api/v1/acesso/verificacoes").header("X-Api-Key", "chave-catraca-pam-01-local")
                .header("X-Pulso-Catraca", "SAV-01").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.catraca").isEqualTo("PAM-01");
    }

    @Test
    @DisplayName("Uma catraca não chama o relatório financeiro (403)")
    void catracaNaoLeRelatorio() {
        cliente.get().uri("/api/v1/relatorios/inadimplentes-frequentes").header("X-Api-Key", "chave-catraca-sav-01-local")
                .exchange()
                .expectStatus().isForbidden()
                .expectBody().jsonPath("$.title").isEqualTo("Acesso negado");
    }

    @Test
    @DisplayName("Rotas /interno não são publicadas, nem para o painel")
    void internoNaoPublicado() {
        cliente.post().uri("/interno/cobrancas").header("X-Api-Key", "chave-painel-local").exchange()
                .expectStatus().isNotFound()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    @DisplayName("Seção 16: com o Financeiro fora do ar, suas rotas dão 503 e as do Matrículas seguem funcionando")
    void financeiroForaDoAr() {
        cliente.get().uri("/api/v1/mensalidades?alunoId=1").header("X-Api-Key", "chave-painel-local").exchange()
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.title").isEqualTo("Serviço indisponível");
        cliente.get().uri("/api/v1/planos").header("X-Api-Key", "chave-painel-local").exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("Swagger: a interface e os documentos OpenAPI dos serviços abrem sem chave")
    void documentacaoPublica() {
        cliente.get().uri("/swagger-ui.html").exchange().expectStatus().is3xxRedirection();
        cliente.get().uri("/documentacao/aulas").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.caminho").isEqualTo("/v3/api-docs");
    }
}
