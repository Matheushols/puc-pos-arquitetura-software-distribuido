package br.pucminas.aval.entrada;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 14 through the entry API: routing, keys, internal routes and a service that is down. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EntradaTest {

    private static final String APP = "chave-app-local";
    private static final String PAINEL = "chave-painel-local";

    @Autowired
    WebTestClient cliente;

    @DynamicPropertySource
    static void servicos(DynamicPropertyRegistry registro) {
        for (String servico : new String[]{"solicitacoes", "simulador", "clientes", "credito", "contratos"}) {
            registro.add(servico.toUpperCase() + "_URL", () -> ServicosFalsos.url(servico));
        }
        registro.add("INFRA_URL", () -> "http://localhost:" + portaLivre());
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
            "POST, /api/v1/simulacoes,                     simulador",
            "POST, /api/v1/solicitacoes,                   solicitacoes",
            "GET,  /api/v1/solicitacoes/p-1,               solicitacoes",
            "POST, /api/v1/solicitacoes/p-1/aceite,        solicitacoes",
            "POST, /api/v1/solicitacoes/p-1/chave-pix,     solicitacoes",
            "POST, /api/v1/clientes/c-1/documentos,        clientes"})
    void oAppChegaAoServicoCertoSemLevarAChave(String metodo, String caminho, String servico) {
        cliente.method(HttpMethod.valueOf(metodo)).uri(caminho).header("X-Api-Key", APP).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.servico").isEqualTo(servico)
                .jsonPath("$.caminho").isEqualTo(caminho)
                .jsonPath("$.chave").isEqualTo("null");
    }

    @Test
    void soOPainelChegaAFilaEADecisaoDoAnalista() {
        cliente.get().uri("/api/v1/analises?status=PENDENTE").header("X-Api-Key", PAINEL).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.servico").isEqualTo("credito");
        cliente.post().uri("/api/v1/analises/p-1/decisao").header("X-Api-Key", APP).exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void semChaveE401() {
        cliente.get().uri("/api/v1/solicitacoes/p-1").exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.title").isEqualTo("Não autenticado");
    }

    @Test
    void rotasInternasNaoSaemDaRedeNemComAChaveDoPainel() {
        cliente.post().uri("/interno/v1/pix").header("X-Api-Key", PAINEL).exchange().expectStatus().isNotFound();
        cliente.post().uri("/api/v1/../interno/v1/caixa/reservas").header("X-Api-Key", PAINEL).exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void callbackDeAssinaturaEPublicoPorqueOContratosConfereOHmac() {
        cliente.post().uri("/api/v1/assinaturas/callback").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.servico").isEqualTo("contratos");
    }

    @Test
    void servicoForaDoArDa503SoNasRotasDele() {
        cliente.get().uri("/api/v1/auditoria/p-1").header("X-Api-Key", PAINEL).exchange()
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.title").isEqualTo("Serviço indisponível");
        cliente.get().uri("/api/v1/solicitacoes/p-1").header("X-Api-Key", APP).exchange().expectStatus().isOk();
    }

    @Test
    void documentacaoDosServicosEPublica() {
        cliente.get().uri("/documentacao/solicitacoes").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.caminho").isEqualTo("/v3/api-docs")
                .jsonPath("$.servers[0].url").isEqualTo("/")
                .jsonPath("$.components.securitySchemes.chave.name").isEqualTo("X-Api-Key");
    }

    @Test
    void aDocumentacaoEscondeAsRotasInternasEMarcaOCallbackSemChave() {
        String documento = """
                {"servers":[{"url":"http://contratos:8080"}],"paths":{
                  "/interno/v1/contratos":{"post":{}},
                  "/api/v1/assinaturas/callback":{"post":{}}}}""";

        String ajustado = new DocumentacaoDaEntradaGatewayFilterFactory(null).ajustar(documento);

        assertThat(ajustado)
                .doesNotContain("/interno/")
                .doesNotContain("contratos:8080")
                .contains("\"/api/v1/assinaturas/callback\":{\"post\":{\"security\":[]}}");
    }

    private static int portaLivre() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
