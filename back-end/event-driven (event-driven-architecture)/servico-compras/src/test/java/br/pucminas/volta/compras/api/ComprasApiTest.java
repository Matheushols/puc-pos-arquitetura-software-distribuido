package br.pucminas.volta.compras.api;

import br.pucminas.volta.compras.agendamento.ConfirmacaoAutomatica;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.testes.EventosPublicados;
import br.pucminas.volta.testes.InfraVolta;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Compras with PostgreSQL, Kafka and Redis: webhook, signature, transitions and RN03 (T04, T16, T29). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ComprasApiTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static EventosPublicados publicados;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ConfirmacaoAutomatica confirmacaoAutomatica;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_compras", "svc_compras");
    }

    @BeforeAll
    static void observar() {
        publicados = EventosPublicados.observar(INFRA);
    }

    @AfterAll
    static void encerrar() throws InterruptedException {
        publicados.close();
    }

    private Loja passoFirme() {
        return new Loja(http, Loja.PASSO_FIRME, Loja.SEGREDO_PASSO_FIRME);
    }

    @Test
    void compraFeitaRespondeAceitoEPublicaCompraRegistradaComOsTermosDaLoja() {
        UUID julia = UUID.randomUUID();

        ResponseEntity<JsonNode> resposta = passoFirme().compraFeita("PF-88231", julia, "399.90");

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(resposta.getBody().get("status").asText()).isEqualTo("REGISTRADA");
        Envelope<CompraRegistrada> evento = publicados.aguardar(CompraRegistrada.class, c -> c.usuarioId().equals(julia));
        assertThat(evento.dados().valor()).isEqualByComparingTo("399.90");
        assertThat(evento.dados().percentualLoja()).isEqualByComparingTo("6.00");
        assertThat(evento.dados().tetoLoja()).isEqualByComparingTo("40.00");
        assertThat(evento.chave()).isEqualTo(julia.toString());
        assertThat(evento.produtor()).isEqualTo("servico-compras");
    }

    @Test
    void mesmoAvisoDeCompraDuasVezesGeraUmaCompraEUmEvento() {
        UUID usuario = UUID.randomUUID();
        String pedido = "PF-" + UUID.randomUUID();

        assertThat(passoFirme().compraFeita(pedido, usuario, "120.00").getBody().get("efeito").asBoolean()).isTrue();
        ResponseEntity<JsonNode> repetido = passoFirme().compraFeita(pedido, usuario, "120.00");

        assertThat(repetido.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(repetido.getBody().get("efeito").asBoolean()).isFalse();
        assertThat(contarCompras(pedido)).isEqualTo(1);
        aguardarOutboxVazia();
        assertThat(publicados.todos(CompraRegistrada.class, c -> c.pedidoLoja().equals(pedido))).hasSize(1);
    }

    @Test
    void avisosIguaisAoMesmoTempoGeramUmaSoCompra() {
        UUID usuario = UUID.randomUUID();
        String pedido = "PF-" + UUID.randomUUID();

        var respostas = IntStream.range(0, 6)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> passoFirme().compraFeita(pedido, usuario, "80.00")))
                .map(CompletableFuture::join)
                .toList();

        assertThat(respostas).allSatisfy(r -> assertThat(r.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED));
        assertThat(contarCompras(pedido)).isEqualTo(1);
    }

    @Test
    void confirmarPublicaCompraConfirmadaNaMesmaCorrelacaoDaCompra() {
        UUID usuario = UUID.randomUUID();
        String pedido = "PF-" + UUID.randomUUID();
        passoFirme().compraFeita(pedido, usuario, "399.90");

        assertThat(passoFirme().confirmada(pedido).getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);

        Envelope<CompraRegistrada> registrada = publicados.aguardar(CompraRegistrada.class, c -> c.pedidoLoja().equals(pedido));
        Envelope<CompraConfirmada> confirmada = publicados.aguardar(CompraConfirmada.class,
                c -> c.compraId().equals(registrada.dados().compraId()));
        assertThat(confirmada.correlacaoId()).isEqualTo(registrada.correlacaoId());
        assertThat(confirmada.dados().automatica()).isFalse();
        assertThat(confirmada.dados().valor()).isEqualByComparingTo("399.90");
    }

    @Test
    void confirmarUmaCompraCanceladaDa409() {
        String pedido = "ST-" + UUID.randomUUID();
        passoFirme().compraFeita(pedido, UUID.randomUUID(), "249.00");
        passoFirme().cancelada(pedido);

        ResponseEntity<JsonNode> resposta = passoFirme().confirmada(pedido);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        Envelope<CompraRegistrada> registrada = publicados.aguardar(CompraRegistrada.class, c -> c.pedidoLoja().equals(pedido));
        publicados.aguardar(CompraCancelada.class, c -> c.compraId().equals(registrada.dados().compraId()));
        aguardarOutboxVazia();
        assertThat(publicados.todos(CompraConfirmada.class, c -> c.compraId().equals(registrada.dados().compraId()))).isEmpty();
    }

    @Test
    void decidirUmPedidoQueALojaNaoAvisouDa404() {
        assertThat(passoFirme().confirmada("PF-inexistente").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void assinaturaInvalidaOuAntigaDa401ENaoGravaNada() {
        String pedido = "PF-" + UUID.randomUUID();
        String corpo = "{\"tipo\":\"COMPRA_FEITA\",\"pedido\":\"%s\",\"usuarioId\":\"%s\",\"valor\":10.00}"
                .formatted(pedido, UUID.randomUUID());

        assertThat(passoFirme().enviar(corpo, Instant.now().getEpochSecond(), "segredo-falso").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(passoFirme().enviar(corpo, Instant.now().minusSeconds(600).getEpochSecond(), Loja.SEGREDO_PASSO_FIRME)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(new Loja(http, UUID.randomUUID(), Loja.SEGREDO_PASSO_FIRME).enviar(corpo).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(contarCompras(pedido)).isZero();
    }

    @Test
    void avisoSemValorDa422() {
        String corpo = "{\"tipo\":\"COMPRA_FEITA\",\"pedido\":\"PF-1\",\"usuarioId\":\"%s\"}".formatted(UUID.randomUUID());

        assertThat(passoFirme().enviar(corpo).getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void lojaCadastradaRecebeOSegredoUmaVezEJaPodeAssinarWebhooks() {
        ResponseEntity<JsonNode> criada = http.postForEntity("/api/v1/lojas",
                Map.of("nome", "Casa Bela", "percentual", 3.5, "teto", 30), JsonNode.class);

        assertThat(criada.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Loja casaBela = new Loja(http, UUID.fromString(criada.getBody().get("id").asText()),
                criada.getBody().get("segredoWebhook").asText());
        assertThat(casaBela.compraFeita("CB-1", UUID.randomUUID(), "50.00").getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(http.getForObject("/api/v1/lojas", String.class)).doesNotContain(casaBela.segredo());
        assertThat(jdbc.queryForObject("SELECT segredo_webhook_cifrado FROM loja_parceira WHERE id = ?", String.class,
                casaBela.id())).doesNotContain(casaBela.segredo());
    }

    @Test
    void lojaComPercentualAcimaDe100Da422() {
        ResponseEntity<JsonNode> resposta = http.postForEntity("/api/v1/lojas",
                Map.of("nome", "Exagero", "percentual", 150, "teto", 30), JsonNode.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void comprasDoUsuarioListamAsMaisRecentesPrimeiro() {
        UUID usuario = UUID.randomUUID();
        passoFirme().compraFeita("PF-A-" + usuario, usuario, "10.00");
        passoFirme().compraFeita("PF-B-" + usuario, usuario, "20.00");

        JsonNode compras = http.getForObject("/api/v1/usuarios/" + usuario + "/compras", JsonNode.class);

        assertThat(compras).hasSize(2);
        assertThat(compras.get(0).get("pedidoLoja").asText()).isEqualTo("PF-B-" + usuario);
    }

    @Test
    void compraSemDecisaoHa90DiasEConfirmadaPelaPlataforma() {
        UUID usuario = UUID.randomUUID();
        String antigo = "PF-ANTIGO-" + usuario;
        String recente = "PF-RECENTE-" + usuario;
        passoFirme().compraFeita(antigo, usuario, "99.00");
        passoFirme().compraFeita(recente, usuario, "99.00");
        jdbc.update("UPDATE compra SET comprada_em = ? WHERE pedido_loja = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(91))), antigo);

        confirmacaoAutomatica.confirmarVencidas();

        Envelope<CompraConfirmada> confirmada = publicados.aguardar(CompraConfirmada.class, c -> c.usuarioId().equals(usuario));
        assertThat(confirmada.dados().automatica()).isTrue();
        assertThat(status(antigo)).isEqualTo("CONFIRMADA");
        assertThat(status(recente)).isEqualTo("REGISTRADA");
    }

    @Test
    void comOKafkaParadoOWebhookContinuaAceitoEOEventoSaiDepois() {
        UUID usuario = UUID.randomUUID();
        INFRA.pausarKafka();
        try {
            assertThat(passoFirme().compraFeita("PF-SEM-KAFKA", usuario, "45.00").getStatusCode())
                    .isEqualTo(HttpStatus.ACCEPTED);
        } finally {
            INFRA.retomarKafka();
        }

        publicados.aguardar(CompraRegistrada.class, c -> c.usuarioId().equals(usuario));
    }

    private int contarCompras(String pedido) {
        return jdbc.queryForObject("SELECT count(*) FROM compra WHERE pedido_loja = ?", Integer.class, pedido);
    }

    private String status(String pedido) {
        return jdbc.queryForObject("SELECT status FROM compra WHERE pedido_loja = ?", String.class, pedido);
    }

    private void aguardarOutboxVazia() {
        await().atMost(Duration.ofSeconds(30)).until(() ->
                jdbc.queryForObject("SELECT count(*) FROM outbox WHERE publicado_em IS NULL", Integer.class) == 0);
    }
}
