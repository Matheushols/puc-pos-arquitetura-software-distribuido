package br.pucminas.volta.antifraude.api;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.antifraude.AnaliseConcluida;
import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.antifraude.Resultado;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.testes.EventosPublicados;
import br.pucminas.volta.testes.InfraVolta;
import br.pucminas.volta.testes.ProdutorDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Antifraude consuming real events: the sliding window in Redis and its database fallback (T10-T14). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AntifraudeTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static EventosPublicados publicados;
    private static ProdutorDeTeste produtor;

    @Autowired
    TestRestTemplate http;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_antifraude", "svc_antifraude");
    }

    @BeforeAll
    static void observar() {
        publicados = EventosPublicados.observar(INFRA);
        produtor = new ProdutorDeTeste(INFRA);
    }

    @AfterAll
    static void encerrar() throws InterruptedException {
        produtor.close();
        publicados.close();
    }

    @Test
    void seisComprasEm59MinutosTornamASextaSuspeita() {
        UUID usuario = UUID.randomUUID();
        List<Resultado> resultados = comprar(usuario, "21:00", "21:10", "21:20", "21:30", "21:40", "21:59");

        assertThat(resultados).containsExactly(Resultado.APROVADA, Resultado.APROVADA, Resultado.APROVADA,
                Resultado.APROVADA, Resultado.APROVADA, Resultado.SUSPEITA);
    }

    @Test
    void cincoAs10h58EUmaAs11h02TornamASextaSuspeitaPelaJanelaDeslizante() {
        UUID usuario = UUID.randomUUID();
        List<Resultado> resultados = comprar(usuario, "10:58", "10:58", "10:58", "10:58", "10:58", "11:02");

        assertThat(resultados.getLast()).isEqualTo(Resultado.SUSPEITA);
        Envelope<CompraAvaliada> sexta = ultimaAvaliacao(usuario);
        assertThat(sexta.dados().regrasDisparadas()).containsExactly("MAIS_DE_5_COMPRAS_EM_60_MIN");
    }

    @Test
    void seisComprasEm61MinutosNaoSaoSuspeitas() {
        UUID usuario = UUID.randomUUID();
        List<Resultado> resultados = comprar(usuario, "08:00", "08:20", "08:30", "08:40", "08:50", "09:01");

        assertThat(resultados).containsOnly(Resultado.APROVADA);
    }

    @Test
    void comORedisApagadoNoMeioDaJanelaASextaContinuaSuspeita() {
        UUID usuario = UUID.randomUUID();
        comprar(usuario, "14:00", "14:05", "14:10", "14:15", "14:20");

        INFRA.limparRedis();

        assertThat(comprar(usuario, "14:25")).containsExactly(Resultado.SUSPEITA);
    }

    @Test
    void comORedisForaAJanelaEContadaPeloBanco() {
        UUID usuario = UUID.randomUUID();
        List<Resultado> resultados;
        INFRA.pausarRedis();
        try {
            resultados = comprar(usuario, "16:00", "16:05", "16:10", "16:15", "16:20", "16:25");
        } finally {
            INFRA.retomarRedis();
        }

        assertThat(resultados.getLast()).isEqualTo(Resultado.SUSPEITA);
    }

    @Test
    void primeiraCompraAcimaDe3000EntraNaFilaEReprovadaPublicaAnaliseConcluida() {
        UUID usuario = UUID.randomUUID();
        Envelope<CompraRegistrada> compra = registrada(usuario, "3000.01", instante("12:00"));
        produtor.publicar(compra);
        Envelope<CompraAvaliada> avaliada = publicados.aguardar(CompraAvaliada.class,
                a -> a.compraId().equals(compra.dados().compraId()));
        assertThat(avaliada.dados().resultado()).isEqualTo(Resultado.SUSPEITA);
        assertThat(avaliada.causaId()).isEqualTo(compra.eventoId());

        JsonNode fila = http.getForObject("/api/v1/fraude/analises?status=PENDENTE", JsonNode.class);
        assertThat(fila.findValuesAsText("compraId")).contains(compra.dados().compraId().toString());

        ResponseEntity<JsonNode> decisao = decidir(compra.dados().compraId(), false);
        assertThat(decisao.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(decisao.getBody().get("status").asText()).isEqualTo("REPROVADA");
        Envelope<AnaliseConcluida> concluida = publicados.aguardar(AnaliseConcluida.class,
                a -> a.compraId().equals(compra.dados().compraId()));
        assertThat(concluida.dados().aprovada()).isFalse();
        assertThat(concluida.correlacaoId()).isEqualTo(compra.correlacaoId());

        assertThat(decidir(compra.dados().compraId(), true).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void decidirUmaCompraAprovadaPelasRegrasDa409EUmaDesconhecida404() {
        UUID usuario = UUID.randomUUID();
        comprar(usuario, "13:00");
        UUID aprovada = ultimaAvaliacao(usuario).dados().compraId();

        assertThat(decidir(aprovada, true).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(decidir(UUID.randomUUID(), true).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void compraRegistradaEntregueDuasVezesGeraUmaAvaliacao() {
        Envelope<CompraRegistrada> compra = registrada(UUID.randomUUID(), "50.00", instante("15:00"));

        produtor.publicar(compra);
        produtor.publicar(compra);

        publicados.aguardar(CompraAvaliada.class, a -> a.compraId().equals(compra.dados().compraId()));
        comprar(compra.dados().usuarioId(), "15:01");
        assertThat(publicados.todos(CompraAvaliada.class, a -> a.compraId().equals(compra.dados().compraId())))
                .hasSize(1);
    }

    /** Publishes one purchase per time of day (Sao Paulo, on a fixed date) and waits for each evaluation. */
    private List<Resultado> comprar(UUID usuario, String... horarios) {
        return java.util.Arrays.stream(horarios).map(horario -> {
            Envelope<CompraRegistrada> compra = registrada(usuario, "20.00", instante(horario));
            produtor.publicar(compra);
            return publicados.aguardar(CompraAvaliada.class, a -> a.compraId().equals(compra.dados().compraId()))
                    .dados().resultado();
        }).toList();
    }

    private Envelope<CompraAvaliada> ultimaAvaliacao(UUID usuario) {
        return publicados.todos(CompraAvaliada.class, a -> a.usuarioId().equals(usuario)).getLast();
    }

    private ResponseEntity<JsonNode> decidir(UUID compraId, boolean aprovada) {
        return http.postForEntity("/api/v1/fraude/analises/" + compraId,
                Map.of("aprovada", aprovada, "analista", "ana.souza"), JsonNode.class);
    }

    private static Instant instante(String horario) {
        return LocalDateTime.parse("2026-11-20T" + horario).atZone(SAO_PAULO).toInstant();
    }

    private static Envelope<CompraRegistrada> registrada(UUID usuario, String valor, Instant compradoEm) {
        CompraRegistrada compra = new CompraRegistrada(UUID.randomUUID(), usuario, UUID.randomUUID(),
                "P-" + UUID.randomUUID(), new BigDecimal(valor), new BigDecimal("6.00"), new BigDecimal("40.00"),
                compradoEm);
        return Envelope.novo(compra, "servico-compras", Causa.inicial(), Instant.now());
    }
}
