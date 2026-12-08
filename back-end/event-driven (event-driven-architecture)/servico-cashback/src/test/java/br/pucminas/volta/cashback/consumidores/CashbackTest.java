package br.pucminas.volta.cashback.consumidores;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.antifraude.AnaliseConcluida;
import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.antifraude.Resultado;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.cashback.CashbackRetido;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.eventos.engajamento.Nivel;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Cashback consuming real events in both arrival orders (T02, T05, T09, T14, T15). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CashbackTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static EventosPublicados publicados;
    private static ProdutorDeTeste produtor;

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TestRestTemplate http;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_cashback", "svc_cashback");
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
    void compraRegistradaEntregueDuasVezesGeraUmCredito() {
        Envelope<CompraRegistrada> registrada = registrada(UUID.randomUUID(), "399.90");

        publicar(registrada);
        publicar(registrada);

        Envelope<CashbackPendenteCriado> pendente = aguardar(CashbackPendenteCriado.class, registrada);
        assertThat(pendente.dados().valor()).isEqualByComparingTo("23.99");
        assertThat(pendente.causaId()).isEqualTo(registrada.eventoId());
        assertThat(pendente.correlacaoId()).isEqualTo(registrada.correlacaoId());
        aguardarProcessamento(registrada);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM credito_cashback WHERE compra_id = ?", Integer.class,
                compraId(registrada))).isEqualTo(1);
        assertThat(todos(CashbackPendenteCriado.class, registrada)).hasSize(1);
    }

    @Test
    void aprovadaEConfirmadaLibera() {
        Envelope<CompraRegistrada> registrada = registrada(UUID.randomUUID(), "399.90");
        publicar(registrada);
        publicar(avaliada(registrada, Resultado.APROVADA));
        aguardarStatus(registrada, "PENDENTE");

        publicar(confirmada(registrada));

        Envelope<CashbackLiberado> liberado = aguardar(CashbackLiberado.class, registrada);
        assertThat(liberado.dados().valor()).isEqualByComparingTo("23.99");
    }

    @Test
    void confirmadaAntesDaAvaliacaoFicaAguardandoAntifraudeEDepoisLibera() {
        Envelope<CompraRegistrada> registrada = registrada(UUID.randomUUID(), "150.00");
        publicar(registrada);
        publicar(confirmada(registrada));
        aguardarStatus(registrada, "AGUARDANDO_ANTIFRAUDE");

        publicar(avaliada(registrada, Resultado.APROVADA));

        aguardar(CashbackLiberado.class, registrada);
        aguardarStatus(registrada, "LIBERADO");
    }

    @Test
    void avaliacaoQueChegaAntesDaCompraEspera() {
        Envelope<CompraRegistrada> registrada = registrada(UUID.randomUUID(), "80.00");

        publicar(avaliada(registrada, Resultado.SUSPEITA));
        await().until(() -> jdbc.queryForObject("SELECT count(*) FROM avaliacao_antecipada WHERE compra_id = ?",
                Integer.class, compraId(registrada)) == 1);
        publicar(registrada);

        aguardar(CashbackRetido.class, registrada);
        aguardarStatus(registrada, "RETIDO");
    }

    @Test
    void suspeitaReprovadaNaAnaliseEstorna() {
        Envelope<CompraRegistrada> registrada = registrada(UUID.randomUUID(), "3000.01");
        publicar(registrada);
        publicar(avaliada(registrada, Resultado.SUSPEITA));
        aguardar(CashbackRetido.class, registrada);

        publicar(analise(registrada, false));

        aguardar(CashbackEstornado.class, registrada);
        aguardarStatus(registrada, "ESTORNADO");
    }

    @Test
    void compraCanceladaComCreditoPendenteEstorna() {
        Envelope<CompraRegistrada> registrada = registrada(UUID.randomUUID(), "249.00");
        publicar(registrada);
        aguardar(CashbackPendenteCriado.class, registrada);

        publicar(Envelope.novo(new CompraCancelada(compraId(registrada), usuario(registrada), "Produto devolvido"),
                "servico-compras", Causa.daCorrelacao(registrada.correlacaoId()), Instant.now()));

        Envelope<CashbackEstornado> estornado = aguardar(CashbackEstornado.class, registrada);
        assertThat(estornado.dados().valor()).isEqualByComparingTo("14.94");
    }

    @Test
    void oNovoNivelValeParaAsComprasRegistradasDepoisENaoParaAsAnteriores() {
        UUID usuario = UUID.randomUUID();
        Envelope<CompraRegistrada> antes = registrada(usuario, "399.90");
        publicar(antes);
        aguardar(CashbackPendenteCriado.class, antes);

        publicar(Envelope.novo(new NivelAlterado(usuario, Nivel.BRONZE, Nivel.PRATA, new BigDecimal("1.1"),
                new BigDecimal("399.90")), "servico-engajamento", Causa.inicial(), Instant.now()));
        await().until(() -> jdbc.queryForList("SELECT multiplicador FROM nivel_local WHERE usuario_id = ?",
                BigDecimal.class, usuario).size() == 1);
        Envelope<CompraRegistrada> depois = registrada(usuario, "200.00");
        Envelope<CompraRegistrada> grande = registrada(usuario, "900.00");
        publicar(depois);
        publicar(grande);

        assertThat(aguardar(CashbackPendenteCriado.class, depois).dados().valor()).isEqualByComparingTo("13.20");
        assertThat(aguardar(CashbackPendenteCriado.class, grande).dados().valor()).isEqualByComparingTo("40.00");
        JsonNode creditos = http.getForObject("/api/v1/usuarios/" + usuario + "/cashbacks", JsonNode.class);
        assertThat(creditos.findValues("valor").stream().map(JsonNode::decimalValue).toList())
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactlyInAnyOrder(new BigDecimal("23.99"), new BigDecimal("13.20"), new BigDecimal("40.00"));
    }

    @Test
    void confirmacaoDeUmaCompraSemCreditoVaiParaADlq() {
        Envelope<CompraRegistrada> nuncaRegistrada = registrada(UUID.randomUUID(), "10.00");
        Envelope<CompraConfirmada> confirmada = confirmada(nuncaRegistrada);

        publicar(confirmada);

        await().atMost(Duration.ofSeconds(30)).until(() -> publicados.naDlq(br.pucminas.volta.eventos.Topico.COMPRAS)
                .stream().anyMatch(r -> r.value().contains(confirmada.eventoId().toString())));
    }

    private void publicar(Envelope<?> evento) {
        produtor.publicar(evento);
    }

    private <T extends Evento> Envelope<T> aguardar(Class<T> tipo, Envelope<CompraRegistrada> compra) {
        return publicados.aguardar(tipo, evento -> compraDe(evento).equals(compraId(compra)));
    }

    private <T extends Evento> List<Envelope<T>> todos(Class<T> tipo, Envelope<CompraRegistrada> compra) {
        return publicados.todos(tipo, evento -> compraDe(evento).equals(compraId(compra)));
    }

    private void aguardarStatus(Envelope<CompraRegistrada> compra, String status) {
        await().atMost(Duration.ofSeconds(30)).until(() -> status.equals(jdbc.query(
                "SELECT status FROM credito_cashback WHERE compra_id = ?",
                rs -> rs.next() ? rs.getString(1) : null, compraId(compra))));
    }

    /** Events of one user share a partition: once a later event is applied, the earlier ones were too. */
    private void aguardarProcessamento(Envelope<CompraRegistrada> compra) {
        Envelope<CompraRegistrada> marcador = registrada(usuario(compra), "1.00");
        publicar(marcador);
        aguardar(CashbackPendenteCriado.class, marcador);
    }

    private static UUID compraDe(Evento evento) {
        return switch (evento) {
            case CashbackPendenteCriado e -> e.compraId();
            case CashbackRetido e -> e.compraId();
            case CashbackLiberado e -> e.compraId();
            case CashbackEstornado e -> e.compraId();
            default -> throw new IllegalArgumentException(evento.toString());
        };
    }

    private static UUID compraId(Envelope<CompraRegistrada> compra) {
        return compra.dados().compraId();
    }

    private static UUID usuario(Envelope<CompraRegistrada> compra) {
        return compra.dados().usuarioId();
    }

    private static Envelope<CompraRegistrada> registrada(UUID usuario, String valor) {
        CompraRegistrada compra = new CompraRegistrada(UUID.randomUUID(), usuario, UUID.randomUUID(),
                "P-" + UUID.randomUUID(), new BigDecimal(valor), new BigDecimal("6.00"), new BigDecimal("40.00"),
                Instant.now());
        return Envelope.novo(compra, "servico-compras", Causa.inicial(), Instant.now());
    }

    private static Envelope<CompraConfirmada> confirmada(Envelope<CompraRegistrada> compra) {
        return Envelope.novo(new CompraConfirmada(compraId(compra), usuario(compra), compra.dados().valor(),
                Instant.now(), false), "servico-compras", Causa.daCorrelacao(compra.correlacaoId()), Instant.now());
    }

    private static Envelope<CompraAvaliada> avaliada(Envelope<CompraRegistrada> compra, Resultado resultado) {
        return Envelope.novo(new CompraAvaliada(compraId(compra), usuario(compra), resultado, List.of()),
                "servico-antifraude", Causa.de(compra), Instant.now());
    }

    private static Envelope<AnaliseConcluida> analise(Envelope<CompraRegistrada> compra, boolean aprovada) {
        return Envelope.novo(new AnaliseConcluida(compraId(compra), usuario(compra), aprovada),
                "servico-antifraude", Causa.daCorrelacao(compra.correlacaoId()), Instant.now());
    }
}
