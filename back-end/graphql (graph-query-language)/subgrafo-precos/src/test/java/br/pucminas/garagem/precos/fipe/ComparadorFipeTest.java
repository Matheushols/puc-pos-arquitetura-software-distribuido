package br.pucminas.garagem.precos.fipe;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ComparadorFipeTest {

    /** T03, T04, the price after the drop, exactly 3%, a hair under 3% and above the reference. */
    @ParameterizedTest
    @CsvSource({"68900,71200,3.23,true", "69300,71200,2.67,false", "66900,71200,6.04,true", "69064,71200,3.00,true",
        "69064.01,71200,3.00,false", "73000,71200,-2.53,false"})
    void selo(BigDecimal preco, BigDecimal referencia, double diferenca, boolean selo) {
        assertThat(ComparadorFipe.diferencaPercentual(preco, referencia)).isEqualTo(diferenca);
        assertThat(ComparadorFipe.abaixoDaFipe(preco, referencia)).isEqualTo(selo);
    }
}
