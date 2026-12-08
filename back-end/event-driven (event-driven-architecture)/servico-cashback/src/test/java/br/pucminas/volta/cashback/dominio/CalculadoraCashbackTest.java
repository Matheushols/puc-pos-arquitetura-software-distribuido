package br.pucminas.volta.cashback.dominio;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** RN04 with the numbers of section 16 (T01-T03). */
class CalculadoraCashbackTest {

    @ParameterizedTest(name = "{0} a {1}% x {2}, teto {3} = {4}")
    @CsvSource({
            "399.90, 6.00, 1.00, 40.00, 23.99",   // T01: 23.994 rounds down
            "200.00, 6.00, 1.10, 40.00, 13.20",   // T02: Prata
            "900.00, 6.00, 1.10, 40.00, 40.00",   // T03: 59.40 capped
            "249.00, 4.00, 1.00, 25.00, 9.96",    // the headphones of section 16
            "100.00, 3.33, 1.25, 50.00, 4.16",    // 4.1625 rounds HALF_UP before the cap
            "0.10, 5.00, 1.00, 10.00, 0.01"})     // 0.005 rounds up
    void calculaArredondaEAplicaOTeto(String valor, String percentual, String multiplicador, String teto, String esperado) {
        BigDecimal cashback = CalculadoraCashback.calcular(new BigDecimal(valor), new BigDecimal(percentual),
                new BigDecimal(multiplicador), new BigDecimal(teto));

        assertThat(cashback).isEqualTo(new BigDecimal(esperado));
    }
}
