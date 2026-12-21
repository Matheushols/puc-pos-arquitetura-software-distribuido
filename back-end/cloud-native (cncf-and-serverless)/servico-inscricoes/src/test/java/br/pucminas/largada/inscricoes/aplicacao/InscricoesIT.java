package br.pucminas.largada.inscricoes.aplicacao;

import br.pucminas.largada.inscricoes.dados.Provas;
import br.pucminas.largada.inscricoes.dominio.GeradorDeCpf;
import br.pucminas.largada.inscricoes.dominio.Lote;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InscricoesIT {

    private static final AtomicLong CPFS = new AtomicLong(System.nanoTime() % 1_000_000);
    private static final HttpServer PAGAMENTOS = pagamentosSimulado();

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrar(registro);
        registro.add("largada.pagamentos-url", () -> "http://localhost:" + PAGAMENTOS.getAddress().getPort());
    }

    @AfterAll
    static void pararPagamentos() {
        PAGAMENTOS.stop(0);
    }

    @LocalServerPort
    int porta;
    @Autowired
    Provas provas;
    @Autowired
    Rotinas rotinas;
    @Autowired
    Eventos eventos;
    @Autowired
    JdbcTemplate jdbc;

    /** T01, at a scale that fits a test: more simultaneous requests than places, and not one place over. */
    @Test
    void reservas_simultaneas_nunca_passam_das_vagas() throws Exception {
        UUID prova = novaProva(200);
        List<Future<ResponseEntity<JsonNode>>> respostas = new ArrayList<>();
        try (ExecutorService corredores = Executors.newFixedThreadPool(48)) {
            for (int i = 0; i < 240; i++) {
                respostas.add(corredores.submit(() -> inscrever(prova, GeradorDeCpf.de(CPFS.incrementAndGet()), "Corredor Teste")));
            }
        }
        Map<Integer, Long> porStatus = new java.util.TreeMap<>();
        for (Future<ResponseEntity<JsonNode>> resposta : respostas) {
            porStatus.merge(resposta.get().getStatusCode().value(), 1L, Long::sum);
        }
        assertThat(porStatus).as("responses by status").containsExactlyEntriesOf(new java.util.TreeMap<>(Map.of(200, 40L, 201, 200L)));
        assertThat(jdbc.queryForObject("SELECT vendidas FROM prova WHERE id = ?", Integer.class, prova)).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT max(posicao) - min(posicao) + 1 FROM lista_espera WHERE prova_id = ?",
                Long.class, prova)).isEqualTo(40);
    }

    /** T03. */
    @Test
    void o_mesmo_cpf_nao_se_inscreve_duas_vezes() {
        UUID prova = novaProva(10);
        String cpf = GeradorDeCpf.de(CPFS.incrementAndGet());

        assertThat(inscrever(prova, cpf, "Ana Souza").getStatusCode().value()).isEqualTo(201);
        ResponseEntity<JsonNode> segunda = inscrever(prova, cpf, "Ana Souza");

        assertThat(segunda.getStatusCode().value()).isEqualTo(409);
        assertThat(segunda.getBody().path("type").asText()).endsWith("/problemas/cpf-ja-inscrito");
    }

    /** T02: fifteen minutes without paying, and the place goes to the first of the waiting list. */
    @Test
    void reserva_vencida_libera_a_vaga_para_o_primeiro_da_espera() {
        UUID prova = novaProva(1);
        JsonNode reservada = inscrever(prova, GeradorDeCpf.de(CPFS.incrementAndGet()), "Bruno Lima").getBody();
        JsonNode espera = inscrever(prova, GeradorDeCpf.de(CPFS.incrementAndGet()), "Carla Dias").getBody();
        assertThat(espera.path("posicao").asLong()).isEqualTo(1);

        jdbc.update("UPDATE inscricao SET reservada_ate = now() - interval '1 second' WHERE id = ?::uuid",
                reservada.path("id").asText());
        rotinas.expirarReservas();

        JsonNode inscricao = api().get().uri("/api/inscricoes/{id}", reservada.path("id").asText()).retrieve().body(JsonNode.class);
        JsonNode lugar = api().get().uri("/api/inscricoes/espera/{id}", espera.path("esperaId").asText()).retrieve().body(JsonNode.class);
        assertThat(inscricao.path("status").asText()).isEqualTo("EXPIRADA");
        assertThat(lugar.path("status").asText()).isEqualTo("OFERTADA");
        assertThat(lugar.path("ofertaAte").asText()).isNotBlank();
    }

    @Test
    void pagamento_confirmado_da_numero_de_peito_e_chip_e_avisa_resultados() throws Exception {
        UUID prova = novaProva(10);
        JsonNode reservada = inscrever(prova, GeradorDeCpf.de(CPFS.incrementAndGet()), "Diego Alves").getBody();
        String id = reservada.path("id").asText();

        eventos.publicar("eventos.pagamento.confirmado", "pagamento-confirmado-" + id,
                Map.of("inscricaoId", id, "idExterno", "cob-" + id));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            JsonNode inscricao = api().get().uri("/api/inscricoes/{id}", id).retrieve().body(JsonNode.class);
            assertThat(inscricao.path("status").asText()).isEqualTo("CONFIRMADA");
            assertThat(inscricao.path("numeroPeito").asInt()).isEqualTo(1);
            assertThat(inscricao.path("chip").asText()).isEqualTo(prova.toString().substring(0, 8).toUpperCase() + "-00001");
        });
        await().atMost(Duration.ofSeconds(10)).ignoreExceptions().untilAsserted(() -> {
            try (Connection conexao = Nats.connect(Infraestrutura.natsUrl())) {
                var mensagem = conexao.jetStreamManagement().getLastMessage("EVENTOS", "eventos.inscricao.confirmada");
                assertThat(new String(mensagem.getData(), StandardCharsets.UTF_8)).contains(id);
            }
        });
    }

    @Test
    void pagamento_que_chega_depois_da_expiracao_sem_vaga_vira_estorno() {
        UUID prova = novaProva(1);
        JsonNode primeira = inscrever(prova, GeradorDeCpf.de(CPFS.incrementAndGet()), "Elisa Rocha").getBody();
        String id = primeira.path("id").asText();
        jdbc.update("UPDATE inscricao SET reservada_ate = now() - interval '1 second' WHERE id = ?::uuid", id);
        rotinas.expirarReservas();
        assertThat(inscrever(prova, GeradorDeCpf.de(CPFS.incrementAndGet()), "Fabio Reis").getStatusCode().value()).isEqualTo(201);

        eventos.publicar("eventos.pagamento.confirmado", "pagamento-confirmado-" + id, Map.of("inscricaoId", id, "idExterno", "x"));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM saida WHERE assunto = 'eventos.inscricao.estorno-solicitado' AND dados::text LIKE ?",
                Long.class, "%" + id + "%") + publicadosNoFluxo(id)).isPositive());
    }

    private long publicadosNoFluxo(String id) {
        try (Connection conexao = Nats.connect(Infraestrutura.natsUrl())) {
            var mensagem = conexao.jetStreamManagement().getLastMessage("EVENTOS", "eventos.inscricao.estorno-solicitado");
            return new String(mensagem.getData(), StandardCharsets.UTF_8).contains(id) ? 1 : 0;
        } catch (Exception semMensagem) {
            return 0;
        }
    }

    private UUID novaProva(int vagas) {
        UUID id = UUID.randomUUID();
        Instant agora = Instant.now();
        provas.guardar(new Provas.Copia(id, "Prova " + id, agora.plus(Duration.ofDays(30)), agora.minus(Duration.ofHours(1)),
                agora.plus(Duration.ofDays(20)), vagas, List.of(new Lote("unico", new BigDecimal("120.00"), null, null)),
                List.of(new Provas.CategoriaCopia("GERAL", 1, vagas + 100))));
        return id;
    }

    private ResponseEntity<JsonNode> inscrever(UUID prova, String cpf, String nome) {
        return api().post().uri("/api/inscricoes").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("provaId", prova, "cpf", cpf, "nome", nome, "categoria", "GERAL", "meio", "PIX"))
                .retrieve().toEntity(JsonNode.class);
    }

    private RestClient api() {
        return RestClient.builder().baseUrl("http://localhost:" + porta)
                .defaultStatusHandler(HttpStatusCode::isError, (pedido, resposta) -> { }).build();
    }

    /** Pagamentos answers every charge with a Pix code. */
    private static HttpServer pagamentosSimulado() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/interno/cobrancas", troca -> {
                byte[] corpo = ("{\"idExterno\":\"cob-" + UUID.randomUUID() + "\",\"qrCode\":\"00020126pix\",\"status\":\"PENDENTE\"}")
                        .getBytes(StandardCharsets.UTF_8);
                troca.getRequestBody().readAllBytes();
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(200, corpo.length);
                troca.getResponseBody().write(corpo);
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
