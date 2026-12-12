package br.pucminas.trilha.repasses.api;

import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.repasses.eventos.RepasseFechado;
import br.pucminas.trilha.testes.EventosPublicados;
import br.pucminas.trilha.testes.InfraTrilha;
import br.pucminas.trilha.testes.ProdutorDeTeste;
import br.pucminas.trilha.testes.SegurancaDeTeste;
import br.pucminas.trilha.testes.TokensDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** RN15 to RN17 against real PostgreSQL and Kafka, in November 2026 (all refund windows already closed). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(SegurancaDeTeste.class)
class RepassesTest {

    private static final String PAULO = TokensDeTeste.PAULO;
    private static final String OUTRO = "7e8f9a0b-1c2d-4e3f-8a4b-5c6d7e8f9a0b";
    private static EventosPublicados publicados;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        InfraTrilha.postgresEKafka(registro, "trilha_repasses", "svc_repasses");
    }

    @BeforeAll
    static void observar() {
        publicados = EventosPublicados.observar();
    }

    @AfterAll
    static void encerrar() throws InterruptedException {
        publicados.close();
    }

    @Test
    void vendasReembolsoFundoEFechamentoDeNovembro() {
        Instant novembro = Instant.parse("2026-11-10T15:00:00Z");
        UUID venda = UUID.randomUUID();
        UUID reembolsada = UUID.randomUUID();
        UUID assinaturaReembolsada = UUID.randomUUID();
        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new CursoPublicado("docker-do-zero", PAULO, "Docker do zero"));
            produtor.publicar(new CursoPublicado("go-avancado", OUTRO, "Go avançado"));
            produtor.publicar(new VendaAvulsaConfirmada(venda, "diego", "docker-do-zero", new BigDecimal("197.00"),
                    novembro));
            produtor.publicar(new VendaAvulsaConfirmada(reembolsada, "diego2", "docker-do-zero",
                    new BigDecimal("197.00"), novembro));
            produtor.publicar(new Reembolsado("diego2", "COMPRA", reembolsada, "docker-do-zero"));
            for (int i = 0; i < 10; i++) {
                produtor.publicar(new AssinaturaCobrada(UUID.randomUUID(), UUID.randomUUID(), "aluno-" + i,
                        new BigDecimal("49.90"), novembro));
            }
            produtor.publicar(new AssinaturaCobrada(assinaturaReembolsada, UUID.randomUUID(), "arrependido",
                    new BigDecimal("49.90"), novembro));
            produtor.publicar(new Reembolsado("arrependido", "ASSINATURA", assinaturaReembolsada, null));
            produtor.publicar(new MinutosAssistidosDoDia("beatriz", "docker-do-zero", LocalDate.of(2026, 11, 5),
                    600 * 60, "ASSINATURA"));
            produtor.publicar(new MinutosAssistidosDoDia("joao", "go-avancado", LocalDate.of(2026, 11, 6),
                    400 * 60, "ASSINATURA"));
            produtor.publicar(new MinutosAssistidosDoDia("diego", "docker-do-zero", LocalDate.of(2026, 11, 6),
                    999 * 60, "COMPRA"));
        }
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM minutos_mes WHERE competencia = '2026-11'", Integer.class) == 2
                && jdbc.queryForObject("SELECT count(*) FROM lancamento_repasse WHERE status = 'CANCELADO'",
                Integer.class) == 1
                && jdbc.queryForObject("SELECT count(*) FROM receita_assinatura WHERE estornada", Integer.class) == 1);

        JsonNode antes = extrato(TokensDeTeste.paulo(), "2026-11", null).getBody();
        assertThat(antes.get("lancamentos")).hasSize(2);
        assertThat(antes.get("provisorio").decimalValue()).as("T06").isEqualByComparingTo("132.38");

        JsonNode fechamento = fechar("2026-11").getBody();
        // 10 x 49,90 = 499,00; net 479,04; fund 239,52 split 600:400.
        assertThat(fechamento.get("fundo").decimalValue()).isEqualByComparingTo("239.52");
        assertThat(fechamento.get("minutosTotais").asLong()).isEqualTo(1000);
        RepasseFechado paulo = publicados.aguardar(RepasseFechado.class, e -> e.instrutorId().equals(PAULO));
        assertThat(paulo.competencia()).isEqualTo("2026-11");
        assertThat(paulo.total()).isEqualByComparingTo(new BigDecimal("143.71").add(new BigDecimal("132.38")));
        assertThat(publicados.aguardar(RepasseFechado.class, e -> e.instrutorId().equals(OUTRO)).total())
                .isEqualByComparingTo("95.81");
        assertThat(fechar("2026-11").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void t20TokenDeAlunoE403() {
        assertThat(extrato(TokensDeTeste.aluno(), "2026-12", null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void t21InstrutorAPedindoORepasseDoInstrutorBE403() {
        assertThat(extrato(TokensDeTeste.paulo(), "2026-12", OUTRO).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(extrato(TokensDeTeste.admin(), "2026-12", OUTRO).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<JsonNode> extrato(String token, String competencia, String instrutor) {
        return http.exchange("/api/v1/repasses/" + competencia + (instrutor == null ? "" : "?instrutorId=" + instrutor),
                HttpMethod.GET, new HttpEntity<>(bearer(token)), JsonNode.class);
    }

    private ResponseEntity<JsonNode> fechar(String competencia) {
        return http.exchange("/api/v1/repasses/" + competencia + "/fechamento", HttpMethod.POST,
                new HttpEntity<>(bearer(TokensDeTeste.admin())), JsonNode.class);
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setBearerAuth(token);
        return cabecalhos;
    }

    record CursoPublicado(String cursoId, String instrutorId, String titulo) implements Evento {
        public String topico() {
            return "catalogo";
        }

        public String chave() {
            return cursoId;
        }
    }

    record VendaAvulsaConfirmada(UUID compraId, String alunoId, String cursoId, BigDecimal valor, Instant pagaEm)
            implements Evento {
        public String topico() {
            return "assinaturas";
        }

        public String chave() {
            return alunoId;
        }
    }

    record AssinaturaCobrada(UUID assinaturaId, UUID cobrancaId, String alunoId, BigDecimal valor, Instant cobradaEm)
            implements Evento {
        public String topico() {
            return "assinaturas";
        }

        public String chave() {
            return alunoId;
        }
    }

    record Reembolsado(String alunoId, String origem, UUID referenciaId, String cursoId) implements Evento {
        public String topico() {
            return "assinaturas";
        }

        public String chave() {
            return alunoId;
        }
    }

    record MinutosAssistidosDoDia(String alunoId, String cursoId, LocalDate dia, int segundos, String origem)
            implements Evento {
        public String topico() {
            return "aprendizado";
        }

        public String chave() {
            return alunoId;
        }
    }
}
