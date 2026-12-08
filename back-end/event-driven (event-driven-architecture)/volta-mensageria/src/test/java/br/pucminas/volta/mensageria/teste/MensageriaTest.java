package br.pucminas.volta.mensageria.teste;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.JsonEventos;
import br.pucminas.volta.eventos.Topico;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.mensageria.ConfiguracaoMensageria;
import br.pucminas.volta.mensageria.outbox.Publicador;
import br.pucminas.volta.mensageria.outbox.RelayDaOutbox;
import br.pucminas.volta.testes.EventosPublicados;
import br.pucminas.volta.testes.InfraVolta;
import br.pucminas.volta.testes.ProdutorDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/** Section 10 with a test consumer: outbox, idempotence, retries and DLQ (T05-T08 and T24-T26 at library level). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MensageriaTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static EventosPublicados publicados;
    private static ProdutorDeTeste produtor;

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    Publicador publicador;
    @Autowired
    RelayDaOutbox relay;
    @Autowired
    TransactionTemplate transacao;
    @Autowired
    StringRedisTemplate redis;
    @Autowired
    ConsumidorDeTeste consumidor;
    @Autowired
    TestRestTemplate http;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_compras", "svc_compras");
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
    void eventoEntregueDuasVezesTemUmSoEfeito() {
        Envelope<CompraRegistrada> evento = compra("PF-1");

        produtor.publicar(evento);
        produtor.publicar(evento);
        aguardarProcessamentoDoUsuario(evento);

        assertThat(efeitos(evento)).isEqualTo(1);
    }

    @Test
    void eventoJaProcessadoComRedisVazioEBarradoPeloBanco() {
        Envelope<CompraRegistrada> evento = compra("PF-2");
        produtor.publicar(evento);
        await().until(() -> efeitos(evento) == 1);
        assertThat(redis.hasKey("evt:teste:" + evento.eventoId())).isTrue();

        INFRA.limparRedis();
        produtor.publicar(evento);
        aguardarProcessamentoDoUsuario(evento);

        assertThat(efeitos(evento)).isEqualTo(1);
    }

    @Test
    void falhaNoProcessamentoNaoMarcaORedisEANovaTentativaAplicaUmaVez() {
        Envelope<CompraRegistrada> evento = compra("FALHA-UMA");

        produtor.publicar(evento);

        await().until(() -> efeitos(evento) == 1);
        assertThat(redis.hasKey("evt:teste:" + evento.eventoId())).isTrue();
        assertThat(publicadosNaOutbox(evento)).as("a reação da tentativa que falhou foi desfeita").isEqualTo(1);
    }

    @Test
    void oRelayPublicaDepoisOQueFicouNaOutboxEUmaRepeticaoNaoDuplicaOEfeito() {
        Envelope<CompraRegistrada> evento = transacao.execute(status ->
                publicador.publicar(compra("PF-3").dados(), Causa.inicial()));

        assertThat(publicados.todos(CompraRegistrada.class, c -> c.compraId().equals(evento.dados().compraId())))
                .as("antes do relay nada chega ao Kafka").isEmpty();

        relay.publicarPendentes();
        publicados.aguardar(CompraRegistrada.class, c -> c.compraId().equals(evento.dados().compraId()));

        jdbc.update("UPDATE outbox SET publicado_em = NULL WHERE evento_id = ?", evento.eventoId());
        relay.publicarPendentes();
        await().until(() -> publicados.todos(CompraRegistrada.class,
                c -> c.compraId().equals(evento.dados().compraId())).size() == 2);

        aguardarProcessamentoDoUsuario(evento);
        assertThat(efeitos(evento)).isEqualTo(1);
    }

    @Test
    void aReacaoLevaACorrelacaoDaCadeiaEOEventoQueACausou() {
        Envelope<CompraRegistrada> evento = compra("PF-4");
        produtor.publicar(evento);
        await().until(() -> efeitos(evento) == 1);

        relay.publicarPendentes();
        Envelope<CompraCancelada> reacao = publicados.aguardar(CompraCancelada.class,
                c -> c.compraId().equals(evento.dados().compraId()));

        assertThat(reacao.correlacaoId()).isEqualTo(evento.correlacaoId());
        assertThat(reacao.causaId()).isEqualTo(evento.eventoId());
        assertThat(reacao.produtor()).isEqualTo("servico-teste");
        assertThat(reacao.chave()).isEqualTo(evento.dados().usuarioId().toString());
    }

    @Test
    void publicarForaDeUmaTransacaoFalha() {
        assertThatThrownBy(() -> publicador.publicar(compra("PF-5").dados(), Causa.inicial()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void versaoDesconhecidaVaiDiretoParaADlqEAParticaoContinua() {
        Envelope<CompraRegistrada> quebrado = compra("PF-99");
        ObjectNode json = (ObjectNode) JsonEventos.mapper().valueToTree(quebrado);
        json.put("versao", 99);
        Envelope<CompraRegistrada> seguinte = compraDoUsuario(quebrado.dados().usuarioId(), "PF-100");

        produtor.publicarTexto(Topico.COMPRAS, quebrado.chave(), json.toString());
        produtor.publicar(seguinte);

        await().until(() -> efeitos(seguinte) == 1);
        ConsumerRecord<String, String> naDlq = aguardarNaDlq(quebrado.eventoId());
        assertThat(efeitos(quebrado)).isZero();
        assertThat(cabecalho(naDlq, ConfiguracaoMensageria.CABECALHO_CONSUMIDOR)).isEqualTo("servico-teste");
    }

    @Test
    void erroTemporarioQuePersisteVaiParaADlqDepoisDasTentativas() {
        Envelope<CompraRegistrada> evento = compra("SEMPRE-FALHA");

        produtor.publicar(evento);

        aguardarNaDlq(evento.eventoId());
        assertThat(efeitos(evento)).isZero();
        assertThat(redis.hasKey("evt:teste:" + evento.eventoId())).isFalse();
    }

    @Test
    void eventoReenviadoDaDlqEProcessadoUmaVez() {
        Envelope<CompraRegistrada> evento = compra("REJEITADA");
        produtor.publicar(evento);
        aguardarNaDlq(evento.eventoId());

        ResponseEntity<JsonNode> lista = http.getForEntity("/api/v1/admin/dlq/compras", JsonNode.class);
        assertThat(lista.getBody().findValuesAsText("eventoId")).contains(evento.eventoId().toString());

        consumidor.consertado = true;
        String reenvio = "/api/v1/admin/dlq/compras/" + evento.eventoId() + "/reenviar";
        assertThat(http.postForEntity(reenvio, null, JsonNode.class).getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        await().until(() -> efeitos(evento) == 1);

        http.postForEntity(reenvio, null, JsonNode.class);
        aguardarProcessamentoDoUsuario(evento);
        assertThat(efeitos(evento)).isEqualTo(1);
    }

    @Test
    void reenviarUmEventoQueNaoEstaNaDlqDa404() {
        ResponseEntity<JsonNode> resposta = http.postForEntity(
                "/api/v1/admin/dlq/compras/" + UUID.randomUUID() + "/reenviar", null, JsonNode.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void comORedisForaOConsumidorSegueCorretoPeloBanco() {
        Envelope<CompraRegistrada> evento = compra("PF-6");
        INFRA.pausarRedis();
        try {
            produtor.publicar(evento);
            produtor.publicar(evento);
            aguardarProcessamentoDoUsuario(evento);
        } finally {
            INFRA.retomarRedis();
        }

        assertThat(efeitos(evento)).isEqualTo(1);
    }

    /** Events of one user stay in one partition: once a later marker is applied, everything before it was too. */
    private void aguardarProcessamentoDoUsuario(Envelope<CompraRegistrada> evento) {
        Envelope<CompraRegistrada> marcador = compraDoUsuario(evento.dados().usuarioId(), "MARCADOR");
        produtor.publicar(marcador);
        await().atMost(Duration.ofSeconds(30)).until(() -> efeitos(marcador) == 1);
    }

    private ConsumerRecord<String, String> aguardarNaDlq(UUID eventoId) {
        return await().atMost(Duration.ofSeconds(30)).until(
                () -> publicados.naDlq(Topico.COMPRAS).stream()
                        .filter(r -> r.value().contains(eventoId.toString())).findFirst(),
                java.util.Optional::isPresent).orElseThrow();
    }

    private int efeitos(Envelope<CompraRegistrada> evento) {
        return jdbc.queryForObject("SELECT count(*) FROM efeito WHERE evento_id = ?", Integer.class, evento.eventoId());
    }

    private int publicadosNaOutbox(Envelope<CompraRegistrada> evento) {
        return jdbc.queryForObject("SELECT count(*) FROM outbox WHERE envelope -> 'dados' ->> 'compraId' = ?",
                Integer.class, evento.dados().compraId().toString());
    }

    private static Envelope<CompraRegistrada> compra(String pedido) {
        return compraDoUsuario(UUID.randomUUID(), pedido);
    }

    private static Envelope<CompraRegistrada> compraDoUsuario(UUID usuarioId, String pedido) {
        CompraRegistrada compra = new CompraRegistrada(UUID.randomUUID(), usuarioId, UUID.randomUUID(), pedido,
                new BigDecimal("100.00"), new BigDecimal("5.00"), new BigDecimal("20.00"), Instant.now());
        return Envelope.novo(compra, "servico-compras", Causa.inicial(), Instant.now());
    }

    private static String cabecalho(ConsumerRecord<String, String> registro, String nome) {
        return new String(registro.headers().lastHeader(nome).value(), StandardCharsets.UTF_8);
    }
}
