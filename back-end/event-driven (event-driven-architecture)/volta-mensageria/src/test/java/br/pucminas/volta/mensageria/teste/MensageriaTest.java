package br.pucminas.volta.mensageria.teste;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.JsonEventos;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.mensageria.MensageriaProperties;
import br.pucminas.volta.mensageria.entrega.EntregaDireta;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import br.pucminas.volta.testes.EventosPublicados;
import br.pucminas.volta.testes.InfraVolta;
import br.pucminas.volta.testes.ProdutorDeTeste;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 10 without a broker: delivery by HTTP after the commit, idempotence in the database, errors to the caller. */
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
    TransactionTemplate transacao;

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
    static void encerrar() {
        produtor.close();
        publicados.close();
    }

    @Test
    void eventoEntregueDuasVezesTemUmSoEfeito() {
        Envelope<CompraRegistrada> evento = compra("PF-1");

        assertThat(produtor.publicar(evento)).isEqualTo(204);
        assertThat(produtor.publicar(evento)).isEqualTo(204);

        assertThat(efeitos(evento)).isEqualTo(1);
        assertThat(reacoes(evento)).isEqualTo(1);
    }

    @Test
    void falhaNoProcessamentoDesfazTudoEQuemEntregouRecebeOErro() {
        Envelope<CompraRegistrada> evento = compra("FALHA-UMA");

        assertThat(produtor.publicar(evento)).as("sem broker, ninguém tenta de novo sozinho").isEqualTo(500);
        assertThat(efeitos(evento)).isZero();
        assertThat(reacoes(evento)).as("a reação da tentativa que falhou não saiu").isZero();

        assertThat(produtor.publicar(evento)).isEqualTo(204);
        assertThat(efeitos(evento)).isEqualTo(1);
        assertThat(reacoes(evento)).isEqualTo(1);
    }

    @Test
    void aReacaoSaiDepoisDoCommitComACorrelacaoDaCadeia() {
        Envelope<CompraRegistrada> evento = compra("PF-4");
        produtor.publicar(evento);

        Envelope<CompraCancelada> reacao = publicados.aguardar(CompraCancelada.class,
                c -> c.compraId().equals(evento.dados().compraId()));

        assertThat(reacao.correlacaoId()).isEqualTo(evento.correlacaoId());
        assertThat(reacao.causaId()).isEqualTo(evento.eventoId());
        assertThat(reacao.produtor()).isEqualTo("servico-teste");
        assertThat(reacao.chave()).isEqualTo(evento.dados().usuarioId().toString());
    }

    @Test
    void transacaoDesfeitaNaoPublicaNada() {
        CompraRegistrada compra = compra("PF-3").dados();

        transacao.executeWithoutResult(status -> {
            publicador.publicar(compra, Causa.inicial());
            status.setRollbackOnly();
        });

        assertThat(publicados.todos(CompraRegistrada.class, c -> c.compraId().equals(compra.compraId()))).isEmpty();
    }

    @Test
    void publicarForaDeUmaTransacaoFalha() {
        assertThatThrownBy(() -> publicador.publicar(compra("PF-5").dados(), Causa.inicial()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void versaoDesconhecidaERecusadaSemEfeito() {
        Envelope<CompraRegistrada> quebrado = compra("PF-99");
        ObjectNode json = (ObjectNode) JsonEventos.mapper().valueToTree(quebrado);
        json.put("versao", 99);

        assertThat(produtor.publicarTexto(json.toString())).isEqualTo(400);
        assertThat(efeitos(quebrado)).isZero();
    }

    @Test
    void regraDeEstadoVioladaVoltaComo422() {
        Envelope<CompraRegistrada> evento = compra("REJEITADA");

        assertThat(produtor.publicar(evento)).isEqualTo(422);
        assertThat(efeitos(evento)).isZero();
    }

    @Test
    void assinanteForaDoArPerdeOEventoSemDerrubarQuemPublicou() {
        EntregaDireta entrega = new EntregaDireta(new MensageriaProperties(
                Map.of("compras", List.of("http://localhost:1")),
                new MensageriaProperties.Entrega(Duration.ofMillis(500), Duration.ofSeconds(1))));

        assertThatCode(() -> entrega.entregar(compra("PF-6"))).doesNotThrowAnyException();
    }

    private int efeitos(Envelope<CompraRegistrada> evento) {
        return jdbc.queryForObject("SELECT count(*) FROM efeito WHERE evento_id = ?", Integer.class, evento.eventoId());
    }

    private long reacoes(Envelope<CompraRegistrada> evento) {
        return publicados.todos(CompraCancelada.class, c -> c.compraId().equals(evento.dados().compraId())).size();
    }

    private static Envelope<CompraRegistrada> compra(String pedido) {
        CompraRegistrada compra = new CompraRegistrada(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), pedido,
                new BigDecimal("100.00"), new BigDecimal("5.00"), new BigDecimal("20.00"), Instant.now());
        return Envelope.novo(compra, "servico-compras", Causa.inicial(), Instant.now());
    }
}
