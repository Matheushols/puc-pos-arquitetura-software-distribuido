package br.pucminas.volta.engajamento.dominio;

import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.eventos.engajamento.Nivel;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** RN13 and RN14 without Spring (T17-T19 at domain level). */
class NiveisEIndicacaoTest {

    private static final Instant AGORA = Instant.parse("2026-12-05T13:00:00Z");
    private static final Indicacao.Bonus BONUS = new Indicacao.Bonus(new BigDecimal("50.00"), new BigDecimal("10.00"),
            new BigDecimal("5.00"));

    @ParameterizedTest
    @CsvSource({"0.00, BRONZE", "299.99, BRONZE", "300.00, PRATA", "1499.99, PRATA", "1500.00, OURO"})
    void nivelPeloTotalDeDozeMeses(String total, Nivel esperado) {
        assertThat(TabelaDeNiveis.nivelPara(new BigDecimal(total))).isEqualTo(esperado);
    }

    @Test
    void de29999Para39990SobeDeBronzeParaPrata() {
        PerfilEngajamento perfil = PerfilEngajamento.novo(UUID.randomUUID(), AGORA);
        assertThat(perfil.recalcular(new BigDecimal("299.99"), AGORA)).isEmpty();

        NivelAlterado alterado = perfil.recalcular(new BigDecimal("399.90"), AGORA).orElseThrow();

        assertThat(alterado.anterior()).isEqualTo(Nivel.BRONZE);
        assertThat(alterado.novo()).isEqualTo(Nivel.PRATA);
        assertThat(alterado.multiplicador()).isEqualByComparingTo("1.1");
        assertThat(alterado.totalDozeMeses()).isEqualByComparingTo("399.90");
    }

    @Test
    void primeiraCompraDe4999NaoDaBonusENemASegundaDa() {
        Indicacao indicacao = new Indicacao(UUID.randomUUID(), UUID.randomUUID());

        assertThat(indicacao.decidir(UUID.randomUUID(), new BigDecimal("49.99"), BONUS, AGORA)).isEmpty();
        assertThat(indicacao.decidir(UUID.randomUUID(), new BigDecimal("500.00"), BONUS, AGORA)).isEmpty();
        assertThat(indicacao.bonusPago()).isFalse();
    }

    @Test
    void primeiraCompraDe50DaBonusUmaVez() {
        UUID indicado = UUID.randomUUID();
        UUID indicador = UUID.randomUUID();
        Indicacao indicacao = new Indicacao(indicado, indicador);

        BonusIndicacaoConcedido bonus = indicacao.decidir(UUID.randomUUID(), new BigDecimal("50.00"), BONUS, AGORA)
                .orElseThrow();

        assertThat(bonus.indicadorId()).isEqualTo(indicador);
        assertThat(bonus.indicadoId()).isEqualTo(indicado);
        assertThat(bonus.valorIndicador()).isEqualByComparingTo("10.00");
        assertThat(bonus.valorIndicado()).isEqualByComparingTo("5.00");
        assertThat(indicacao.decidir(UUID.randomUUID(), new BigDecimal("80.00"), BONUS, AGORA)).isEmpty();
    }
}
