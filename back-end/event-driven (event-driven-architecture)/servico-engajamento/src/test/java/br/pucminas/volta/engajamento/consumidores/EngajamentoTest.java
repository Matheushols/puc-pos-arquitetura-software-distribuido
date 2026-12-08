package br.pucminas.volta.engajamento.consumidores;

import br.pucminas.volta.engajamento.agendamento.RecalculoDiarioDeNiveis;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.carteira.UsuarioCadastrado;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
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
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Engajamento consuming real events (T17-T19, RN15). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EngajamentoTest {

    private static final InfraVolta INFRA = InfraVolta.iniciar();
    private static EventosPublicados publicados;
    private static ProdutorDeTeste produtor;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    RecalculoDiarioDeNiveis recalculoDiario;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        INFRA.registrar(registro, "volta_engajamento", "svc_engajamento");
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
    void totalDe29999Para39990SobeParaPrata() {
        UUID usuario = cadastrado(null);
        confirmar(usuario, "299.99");
        aguardarCompras(usuario, 1);
        assertThat(nivel(usuario).get("nivel").asText()).isEqualTo("BRONZE");

        Envelope<CompraConfirmada> segunda = confirmar(usuario, "99.91");

        Envelope<NivelAlterado> alterado = publicados.aguardar(NivelAlterado.class, n -> n.usuarioId().equals(usuario));
        assertThat(alterado.dados().novo()).isEqualTo(Nivel.PRATA);
        assertThat(alterado.dados().totalDozeMeses()).isEqualByComparingTo("399.90");
        assertThat(alterado.causaId()).isEqualTo(segunda.eventoId());
        JsonNode nivel = nivel(usuario);
        assertThat(nivel.get("proximoNivel").asText()).isEqualTo("OURO");
        assertThat(nivel.get("faltaParaOProximo").decimalValue()).isEqualByComparingTo("1100.10");
    }

    @Test
    void primeiraCompraDe4999NaoDaBonusENemASegunda() {
        UUID indicador = cadastrado(null);
        UUID indicado = cadastrado(indicador);

        confirmar(indicado, "49.99");
        confirmar(indicado, "200.00");
        aguardarCompras(indicado, 2);

        assertThat(publicados.todos(BonusIndicacaoConcedido.class, b -> b.indicadoId().equals(indicado))).isEmpty();
        assertThat(jdbc.queryForObject("SELECT bonus_pago FROM indicacao WHERE indicado_id = ?", Boolean.class, indicado))
                .isFalse();
    }

    @Test
    void primeiraCompraDe50DaBonusUmaVezEASegundaNao() {
        UUID indicador = cadastrado(null);
        UUID indicado = cadastrado(indicador);

        Envelope<CompraConfirmada> primeira = confirmar(indicado, "50.00");
        confirmar(indicado, "80.00");
        aguardarCompras(indicado, 2);

        Envelope<BonusIndicacaoConcedido> bonus = publicados.aguardar(BonusIndicacaoConcedido.class,
                b -> b.indicadoId().equals(indicado));
        assertThat(bonus.dados().indicadorId()).isEqualTo(indicador);
        assertThat(bonus.dados().compraId()).isEqualTo(primeira.dados().compraId());
        assertThat(bonus.chave()).isEqualTo(indicado.toString());
        assertThat(publicados.todos(BonusIndicacaoConcedido.class, b -> b.indicadoId().equals(indicado))).hasSize(1);
    }

    @Test
    void cadastroQueChegaDepoisDaCompraAindaDecideAIndicacao() {
        UUID indicador = UUID.randomUUID();
        UUID indicado = UUID.randomUUID();
        confirmar(indicado, "120.00");
        aguardarCompras(indicado, 1);

        produtor.publicar(Envelope.novo(new UsuarioCadastrado(indicado, indicador, Instant.now()), "servico-carteira",
                Causa.inicial(), Instant.now()));

        assertThat(publicados.aguardar(BonusIndicacaoConcedido.class, b -> b.indicadoId().equals(indicado))
                .dados().indicadorId()).isEqualTo(indicador);
    }

    @Test
    void rankingSomaAsComprasDoMesESeReconstroiSemRedis() {
        UUID grande = cadastrado(null);
        UUID medio = cadastrado(null);
        confirmar(grande, "900000.00");
        confirmar(grande, "100000.00");
        confirmar(medio, "500000.00");
        aguardarCompras(grande, 2);
        aguardarCompras(medio, 1);
        String mes = java.time.YearMonth.now(java.time.ZoneId.of("America/Sao_Paulo")).toString();

        await().untilAsserted(() -> assertThat(totalNoRanking(mes, grande)).isEqualByComparingTo("1000000.00"));
        assertThat(totalNoRanking(mes, medio)).isEqualByComparingTo("500000.00");

        INFRA.limparRedis();
        assertThat(totalNoRanking(mes, grande)).as("reconstruído do banco").isEqualByComparingTo("1000000.00");
        confirmar(medio, "600000.00");
        await().untilAsserted(() -> assertThat(totalNoRanking(mes, medio)).isEqualByComparingTo("1100000.00"));
    }

    @Test
    void rankingSemRedisFicaIndisponivelERankingDeMesSemComprasEVazio() {
        assertThat(http.getForObject("/api/v1/ranking/2001-01", JsonNode.class).get("posicoes")).isEmpty();
        assertThat(http.getForEntity("/api/v1/ranking/janeiro", JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        INFRA.pausarRedis();
        try {
            assertThat(http.getForEntity("/api/v1/ranking/2026-12", JsonNode.class).getStatusCode())
                    .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            INFRA.retomarRedis();
        }
    }

    @Test
    void compraQueSaiDaJanelaDeDozeMesesDerrubaONivelNoRecalculoDiario() {
        UUID usuario = cadastrado(null);
        Envelope<CompraConfirmada> compra = confirmar(usuario, "400.00");
        publicados.aguardar(NivelAlterado.class, n -> n.usuarioId().equals(usuario) && n.novo() == Nivel.PRATA);
        jdbc.update("UPDATE compra_confirmada_local SET confirmada_em = ? WHERE compra_id = ?",
                Timestamp.from(Instant.now().minus(366, ChronoUnit.DAYS)), compra.dados().compraId());

        recalculoDiario.recalcular();

        assertThat(publicados.aguardar(NivelAlterado.class,
                n -> n.usuarioId().equals(usuario) && n.novo() == Nivel.BRONZE).dados().anterior()).isEqualTo(Nivel.PRATA);
        assertThat(nivel(usuario).get("nivel").asText()).isEqualTo("BRONZE");
    }

    @Test
    void usuarioSemPerfilDa404() {
        assertThat(http.getForEntity("/api/v1/usuarios/" + UUID.randomUUID() + "/nivel", JsonNode.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private BigDecimal totalNoRanking(String mes, UUID usuario) {
        JsonNode ranking = http.getForObject("/api/v1/ranking/" + mes, JsonNode.class);
        for (JsonNode posicao : ranking.get("posicoes")) {
            if (posicao.get("usuarioId").asText().equals(usuario.toString())) {
                return posicao.get("total").decimalValue();
            }
        }
        return BigDecimal.ZERO;
    }

    private UUID cadastrado(UUID indicadoPor) {
        UUID usuario = UUID.randomUUID();
        produtor.publicar(Envelope.novo(new UsuarioCadastrado(usuario, indicadoPor, Instant.now()), "servico-carteira",
                Causa.inicial(), Instant.now()));
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM perfil WHERE usuario_id = ?", Integer.class, usuario) == 1);
        return usuario;
    }

    private Envelope<CompraConfirmada> confirmar(UUID usuario, String valor) {
        Envelope<CompraConfirmada> evento = Envelope.novo(new CompraConfirmada(UUID.randomUUID(), usuario,
                new BigDecimal(valor), Instant.now(), false), "servico-compras", Causa.inicial(), Instant.now());
        produtor.publicar(evento);
        return evento;
    }

    private void aguardarCompras(UUID usuario, int quantidade) {
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM compra_confirmada_local WHERE usuario_id = ?", Integer.class, usuario) == quantidade);
    }

    private JsonNode nivel(UUID usuario) {
        return http.getForObject("/api/v1/usuarios/" + usuario + "/nivel", JsonNode.class);
    }
}
