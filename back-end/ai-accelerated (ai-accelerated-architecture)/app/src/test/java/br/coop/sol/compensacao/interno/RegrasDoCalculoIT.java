package br.coop.sol.compensacao.interno;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static br.coop.sol.compensacao.interno.BancoDoCalculo.DISTRIBUIDORA;
import static br.coop.sol.compensacao.interno.BancoDoCalculo.JDBC;
import static br.coop.sol.compensacao.interno.BancoDoCalculo.regra;
import static br.coop.sol.compensacao.interno.BancoDoCalculo.tarifa;
import static br.coop.sol.compensacao.interno.BancoDoCalculo.valorPorKwh;
import static org.assertj.core.api.Assertions.assertThat;

class RegrasDoCalculoIT {

    private static final LocalDate CONECTADA_EM_2024 = LocalDate.of(2024, 8, 15);
    private static final YearMonth ABRIL_DE_2027 = YearMonth.of(2027, 4);

    /** T03 and T04, the border of RN06 and the other years of the transition. */
    @ParameterizedTest
    @CsvSource({
            "2024-08-15, 2027-04, 0.725",
            "2022-05-20, 2027-04, 0.95",
            "2023-01-07, 2027-04, 0.95",
            "2023-01-08, 2027-04, 0.725",
            "2024-08-15, 2026-12, 0.77",
            "2024-08-15, 2028-01, 0.68"})
    void t03t04ValorPorKwhDependeDaConexaoEDoAno(LocalDate conexao, YearMonth mes, BigDecimal esperado) {
        assertThat(valorPorKwh(DISTRIBUIDORA, conexao, mes)).isEqualByComparingTo(esperado);
    }

    @Test
    void semDadoDeVigenciaNaoHaValor() {
        assertThat(valorPorKwh(DISTRIBUIDORA, CONECTADA_EM_2024, YearMonth.of(2029, 1))).isNull();
        assertThat(valorPorKwh(DISTRIBUIDORA, CONECTADA_EM_2024, YearMonth.of(2026, 5))).isNull();
        assertThat(valorPorKwh("Outra", CONECTADA_EM_2024, ABRIL_DE_2027)).isNull();
    }

    /** T06: half a cent goes up. Over double precision, PostgreSQL would give 0.12 and 2.50 its own way. */
    @ParameterizedTest
    @CsvSource({"1, 0.125, 0.13", "1, 0.135, 0.14", "1, 0.124999, 0.12", "3, 0.835, 2.51"})
    void t06MeioCentavoSobe(BigDecimal kwh, BigDecimal valor, BigDecimal esperado) {
        assertThat(JDBC.sql("SELECT compensacao.economia(?, ?)").params(kwh, valor).query(BigDecimal.class).single())
                .isEqualByComparingTo(esperado);
    }

    /** T08: from the 16th on, 1.00 instead of 0.90. Each distributor says how that counts. */
    @Test
    void t08TarifaNovaNoMeioDoMesSegueARegraDaDistribuidora() {
        for (String distribuidora : new String[]{"Proporcional", "Inicio"}) {
            tarifa(distribuidora, LocalDate.of(2027, 1, 1), new BigDecimal("0.90"), BigDecimal.ZERO);
            tarifa(distribuidora, LocalDate.of(2027, 4, 16), new BigDecimal("1.00"), BigDecimal.ZERO);
            regra(distribuidora, distribuidora.equals("Proporcional"));
        }

        assertThat(valorPorKwh("Proporcional", CONECTADA_EM_2024, ABRIL_DE_2027)).isEqualByComparingTo("0.95");
        assertThat(valorPorKwh("Inicio", CONECTADA_EM_2024, ABRIL_DE_2027)).isEqualByComparingTo("0.90");
        assertThat(valorPorKwh("Inicio", CONECTADA_EM_2024, YearMonth.of(2027, 5))).isEqualByComparingTo("1.00");
    }
}
