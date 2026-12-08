package br.pucminas.volta.notificacoes.consumidores;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.carteira.SaldoAtualizado;
import br.pucminas.volta.eventos.carteira.SaquePago;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.eventos.engajamento.Nivel;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
import br.pucminas.volta.notificacoes.aplicacao.EnvioDeNotificacoes;
import br.pucminas.volta.testes.InfraVolta;
import br.pucminas.volta.testes.ProdutorDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** RN16 and RN17 with real events (T27, T30). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(NotificacoesTest.Relogio.class)
class NotificacoesTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static ProdutorDeTeste produtor;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    RelogioDeTeste relogio;
    @Autowired
    KafkaListenerEndpointRegistry ouvintes;
    @Autowired
    EnvioDeNotificacoes envio;

    @TestConfiguration
    static class Relogio {
        @Bean
        RelogioDeTeste relogio() {
            return new RelogioDeTeste();
        }
    }

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_notificacoes", "svc_notificacoes");
    }

    @BeforeAll
    static void produtor() {
        produtor = new ProdutorDeTeste(INFRA);
    }

    @AfterAll
    static void encerrar() {
        produtor.close();
    }

    @AfterEach
    void soltarRelogio() {
        relogio.soltar();
        ouvintes.getListenerContainer("notificacoes").start();
    }

    @Test
    void eventoRepetidoGeraUmaNotificacaoEnviadaUmaVez() {
        UUID usuario = UUID.randomUUID();
        Envelope<CashbackLiberado> liberado = liberado(usuario, "23.99");

        produtor.publicar(liberado);
        produtor.publicar(liberado);
        aguardarEnviadas(usuario, 1);
        aguardarMarcador(usuario);

        JsonNode lista = http.getForObject("/api/v1/usuarios/" + usuario + "/notificacoes", JsonNode.class);
        assertThat(lista.findValuesAsText("mensagem")).containsExactlyInAnyOrder(
                "Seu cashback de R$ 23,99 foi liberado.", "Seu cashback de R$ 0,01 foi liberado.");
    }

    @Test
    void bonusNotificaOsDoisUsuarios() {
        UUID rafael = UUID.randomUUID();
        UUID julia = UUID.randomUUID();

        produtor.publicar(Envelope.novo(new BonusIndicacaoConcedido(rafael, julia, new BigDecimal("10.00"),
                new BigDecimal("5.00"), UUID.randomUUID()), "servico-engajamento", Causa.inicial(), Instant.now()));

        aguardarEnviadas(rafael, 1);
        aguardarEnviadas(julia, 1);
    }

    @Test
    void fatoInternoNaoViraNotificacao() {
        UUID usuario = UUID.randomUUID();
        produtor.publicar(Envelope.novo(new SaldoAtualizado(usuario, BigDecimal.ONE, BigDecimal.ZERO, 1),
                "servico-carteira", Causa.inicial(), Instant.now()));
        aguardarMarcador(usuario);

        assertThat(total(usuario)).isEqualTo(1);
    }

    @Test
    void servicoParadoAoVoltarEnviaOAtrasadoSemDuplicar() {
        UUID julia = UUID.randomUUID();
        ouvintes.getListenerContainer("notificacoes").stop();

        Envelope<CashbackLiberado> liberado = liberado(julia, "23.99");
        produtor.publicar(liberado);
        produtor.publicar(Envelope.novo(new NivelAlterado(julia, Nivel.BRONZE, Nivel.PRATA, new BigDecimal("1.1"),
                new BigDecimal("399.90")), "servico-engajamento", Causa.inicial(), Instant.now()));
        produtor.publicar(Envelope.novo(new BonusIndicacaoConcedido(UUID.randomUUID(), julia, new BigDecimal("10.00"),
                new BigDecimal("5.00"), UUID.randomUUID()), "servico-engajamento", Causa.inicial(), Instant.now()));
        produtor.publicar(liberado);
        assertThat(total(julia)).isZero();

        ouvintes.getListenerContainer("notificacoes").start();

        aguardarEnviadas(julia, 3);
        aguardarMarcador(julia);
        assertThat(total(julia)).as("três atrasadas e o marcador, nenhuma em dobro").isEqualTo(4);
    }

    @Test
    void notificacaoDas23hEsperaAs8hMasSaqueNao() {
        UUID usuario = UUID.randomUUID();
        Instant vinteETresHoras = LocalDateTime.parse("2026-12-05T23:00").atZone(SP).toInstant();
        relogio.fixar(vinteETresHoras);

        produtor.publicar(liberado(usuario, "23.99"));
        produtor.publicar(Envelope.novo(new SaquePago(UUID.randomUUID(), usuario, new BigDecimal("28.99")),
                "servico-carteira", Causa.inicial(), Instant.now()));
        aguardarEnviadas(usuario, 1);

        assertThat(jdbc.queryForObject("SELECT agendada_para FROM notificacao WHERE usuario_id = ? AND tipo = ?",
                java.sql.Timestamp.class, usuario, "CASHBACK_LIBERADO").toInstant())
                .isEqualTo(LocalDateTime.parse("2026-12-06T08:00").atZone(SP).toInstant());
        assertThat(jdbc.queryForObject("SELECT enviada_em IS NOT NULL FROM notificacao WHERE usuario_id = ? AND tipo = ?",
                Boolean.class, usuario, "SAQUE_PAGO")).isTrue();

        relogio.fixar(LocalDateTime.parse("2026-12-06T08:00").atZone(SP).toInstant());
        envio.enviarProntas();
        assertThat(enviadas(usuario)).isEqualTo(2);
    }

    /** Events of one user share a partition: once a later one is stored, the earlier ones were handled. */
    private void aguardarMarcador(UUID usuario) {
        Envelope<CashbackLiberado> marcador = liberado(usuario, "0.01");
        produtor.publicar(marcador);
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM notificacao WHERE evento_id = ?", Integer.class, marcador.eventoId()) == 1);
    }

    private void aguardarEnviadas(UUID usuario, int quantidade) {
        await().atMost(Duration.ofSeconds(30)).until(() -> enviadas(usuario) >= quantidade);
    }

    private int enviadas(UUID usuario) {
        return jdbc.queryForObject("SELECT count(*) FROM notificacao WHERE usuario_id = ? AND enviada_em IS NOT NULL",
                Integer.class, usuario);
    }

    private int total(UUID usuario) {
        return jdbc.queryForObject("SELECT count(*) FROM notificacao WHERE usuario_id = ?", Integer.class, usuario);
    }

    private static Envelope<CashbackLiberado> liberado(UUID usuario, String valor) {
        return Envelope.novo(new CashbackLiberado(UUID.randomUUID(), UUID.randomUUID(), usuario, new BigDecimal(valor)),
                "servico-cashback", Causa.inicial(), Instant.now());
    }
}
