package br.pucminas.trilha.assinaturas.api;

import br.pucminas.trilha.assinaturas.aplicacao.Renovacoes;
import br.pucminas.trilha.assinaturas.eventos.AcessoConcedido;
import br.pucminas.trilha.assinaturas.eventos.AssinaturaCobrada;
import br.pucminas.trilha.assinaturas.eventos.AssinaturaSuspensa;
import br.pucminas.trilha.assinaturas.eventos.PagamentoFalhou;
import br.pucminas.trilha.assinaturas.eventos.Reembolsado;
import br.pucminas.trilha.assinaturas.eventos.VendaAvulsaConfirmada;
import br.pucminas.trilha.assinaturas.pagamento.AssinaturaDoWebhook;
import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.testes.EventosPublicados;
import br.pucminas.trilha.testes.InfraTrilha;
import br.pucminas.trilha.testes.ProdutorDeTeste;
import br.pucminas.trilha.testes.RelogioAjustavel;
import br.pucminas.trilha.testes.SegurancaDeTeste;
import br.pucminas.trilha.testes.TokensDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** RF04 to RF06 against real PostgreSQL and Kafka, with the gateway answering by signed webhook. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "trilha.pagamento.aprovacao-automatica=false",
        "trilha.pagamento.segredo-webhook=" + AssinaturasTest.SEGREDO,
        "trilha.assinaturas.renovacao-cron=-"})
@Import({SegurancaDeTeste.class, AssinaturasTest.Relogio.class})
class AssinaturasTest {

    static final String SEGREDO = "segredo-de-teste";
    /** Noon in Brasilia. */
    private static final Instant INICIO = Instant.parse("2026-12-01T15:00:00Z");

    private static EventosPublicados publicados;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    RelogioAjustavel relogio;
    @Autowired
    Renovacoes renovacoes;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        InfraTrilha.postgresEKafka(registro, "trilha_assinaturas", "svc_assinaturas");
    }

    @BeforeAll
    static void observar() {
        publicados = EventosPublicados.observar();
    }

    @AfterAll
    static void encerrar() throws InterruptedException {
        publicados.close();
    }

    @BeforeEach
    void voltarNoTempo() {
        relogio.definir(INICIO);
    }

    @Test
    void compraAvulsaPeloPrecoDoCatalogoEReembolsoNoSetimoDia() {
        String curso = cursoAVenda("197.00");
        String aluno = UUID.randomUUID().toString();
        String token = TokensDeTeste.aluno(aluno, "Aluna");

        JsonNode compra = enviar("/api/v1/compras", token, Map.of("cursoId", curso)).getBody();
        assertThat(compra.get("valor").decimalValue()).isEqualByComparingTo("197.00");
        assertThat(enviar("/api/v1/compras", token, Map.of("cursoId", curso)).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        String idGateway = idGatewayDaCompra(compra.get("id").asText());
        assertThat(webhook(idGateway, "APROVADA").getBody().get("aplicado").asBoolean()).isTrue();
        assertThat(webhook(idGateway, "APROVADA").getBody().get("aplicado").asBoolean())
                .as("webhook repetido não muda nada").isFalse();

        VendaAvulsaConfirmada venda = publicados.aguardar(VendaAvulsaConfirmada.class, e -> e.alunoId().equals(aluno));
        assertThat(venda.valor()).isEqualByComparingTo("197.00");
        assertThat(publicados.aguardar(AcessoConcedido.class, e -> e.alunoId().equals(aluno)).cursoId())
                .isEqualTo(curso);
        assertThat(acesso(aluno, curso).get("acesso").asBoolean()).isTrue();

        relogio.avancar(Duration.ofDays(7));
        ResponseEntity<JsonNode> reembolso = enviar("/api/v1/compras/" + compra.get("id").asText() + "/reembolso",
                token, null);
        assertThat(reembolso.getStatusCode()).isEqualTo(HttpStatus.OK);
        Reembolsado reembolsado = publicados.aguardar(Reembolsado.class, e -> e.alunoId().equals(aluno));
        assertThat(reembolsado.cursoId()).isEqualTo(curso);
        assertThat(reembolsado.valor()).isEqualByComparingTo("197.00");
        assertThat(acesso(aluno, curso).get("acesso").asBoolean()).isFalse();
    }

    @Test
    void reembolsoNoOitavoDiaE422() {
        String curso = cursoAVenda("29.90");
        String aluno = UUID.randomUUID().toString();
        String token = TokensDeTeste.aluno(aluno, "Aluno");
        String compraId = enviar("/api/v1/compras", token, Map.of("cursoId", curso)).getBody().get("id").asText();
        webhook(idGatewayDaCompra(compraId), "APROVADA");

        relogio.avancar(Duration.ofDays(8));
        ResponseEntity<JsonNode> reembolso = enviar("/api/v1/compras/" + compraId + "/reembolso", token, null);
        assertThat(reembolso.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(reembolso.getHeaders().getContentType().toString()).contains("problem+json");
        assertThat(enviar("/api/v1/compras/" + compraId + "/reembolso", TokensDeTeste.beatriz(), null)
                .getStatusCode()).isIn(HttpStatus.FORBIDDEN, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void renovacaoRecusadaTresVezesSuspendeAAssinatura() {
        String aluno = UUID.randomUUID().toString();
        String token = TokensDeTeste.aluno(aluno, "Aluno");
        JsonNode assinatura = enviar("/api/v1/assinaturas", token, null).getBody();
        assertThat(assinatura.get("status").asText()).isEqualTo("PENDENTE");
        UUID id = UUID.fromString(assinatura.get("id").asText());
        webhook(ultimaCobranca(id), "APROVADA");
        publicados.aguardar(AssinaturaCobrada.class, e -> e.alunoId().equals(aluno));
        assertThat(publicados.aguardar(AcessoConcedido.class, e -> e.alunoId().equals(aluno)).cursoId()).isNull();

        relogio.definir(Instant.parse("2027-01-01T15:00:00Z"));
        for (int dia : new int[]{0, 1, 3, 5}) {
            relogio.definir(Instant.parse("2027-01-01T15:00:00Z").plus(Duration.ofDays(dia)));
            renovacoes.executar();
            webhook(ultimaCobranca(id), "RECUSADA");
        }
        assertThat(publicados.aguardar(AssinaturaSuspensa.class, e -> e.alunoId().equals(aluno)).motivo())
                .isEqualTo("INADIMPLENCIA");
        await().atMost(Duration.ofSeconds(10))
                .until(() -> publicados.todos(PagamentoFalhou.class, e -> e.alunoId().equals(aluno)).size() == 4);
        assertThat(ler("/api/v1/assinaturas/minha", token).get("status").asText()).isEqualTo("SUSPENSA");
    }

    @Test
    void webhookSemAssinaturaValidaE401() {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        cabecalhos.set(AssinaturaDoWebhook.CABECALHO, "sha256=00");
        ResponseEntity<String> resposta = http.exchange("/api/v1/pagamentos/webhook", HttpMethod.POST,
                new HttpEntity<>("{\"idGateway\":\"x\",\"situacao\":\"APROVADA\"}", cabecalhos), String.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void consultaDeAcessoSoParaAContaDeServico() {
        ResponseEntity<String> resposta = http.exchange("/api/v1/acessos?alunoId=a&cursoId=b", HttpMethod.GET,
                new HttpEntity<>(bearer(TokensDeTeste.aluno())), String.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** Publishes the course on the catalog topic, as the Catalogo would, and waits for the local copy. */
    private String cursoAVenda(String preco) {
        String curso = "curso-" + UUID.randomUUID().toString().substring(0, 8);
        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new CursoPublicado(curso, 1, "Curso", new BigDecimal(preco)));
        }
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM curso_a_venda WHERE curso_id = ?", Integer.class, curso) == 1);
        return curso;
    }

    private String idGatewayDaCompra(String compraId) {
        return jdbc.queryForObject("SELECT id_gateway FROM cobranca WHERE compra_id = ?", String.class,
                UUID.fromString(compraId));
    }

    private String ultimaCobranca(UUID assinaturaId) {
        return jdbc.queryForObject("""
                SELECT id_gateway FROM cobranca WHERE assinatura_id = ? ORDER BY criada_em DESC LIMIT 1""",
                String.class, assinaturaId);
    }

    private ResponseEntity<JsonNode> webhook(String idGateway, String situacao) {
        String corpo = "{\"idGateway\":\"" + idGateway + "\",\"situacao\":\"" + situacao + "\",\"motivo\":\"\"}";
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        cabecalhos.set(AssinaturaDoWebhook.CABECALHO, AssinaturaDoWebhook.assinar(SEGREDO, corpo));
        ResponseEntity<JsonNode> resposta = http.exchange("/api/v1/pagamentos/webhook", HttpMethod.POST,
                new HttpEntity<>(corpo, cabecalhos), JsonNode.class);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        return resposta;
    }

    private JsonNode acesso(String aluno, String curso) {
        return http.exchange("/api/v1/acessos?alunoId=" + aluno + "&cursoId=" + curso, HttpMethod.GET,
                new HttpEntity<>(bearer(TokensDeTeste.servico())), JsonNode.class).getBody();
    }

    private JsonNode ler(String caminho, String token) {
        return http.exchange(caminho, HttpMethod.GET, new HttpEntity<>(bearer(token)), JsonNode.class).getBody();
    }

    private ResponseEntity<JsonNode> enviar(String caminho, String token, Object corpo) {
        HttpHeaders cabecalhos = bearer(token);
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(caminho, HttpMethod.POST, new HttpEntity<>(corpo, cabecalhos), JsonNode.class);
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setBearerAuth(token);
        return cabecalhos;
    }

    /** What the Catalogo publishes, with only the fields Assinaturas reads; the type is the simple name. */
    record CursoPublicado(String cursoId, int versao, String titulo, BigDecimal precoAvulso) implements Evento {
        @Override
        public String topico() {
            return "catalogo";
        }

        @Override
        public String chave() {
            return cursoId;
        }
    }

    @TestConfiguration
    static class Relogio {
        @Bean
        RelogioAjustavel relogioAjustavel() {
            return new RelogioAjustavel(INICIO);
        }
    }
}
