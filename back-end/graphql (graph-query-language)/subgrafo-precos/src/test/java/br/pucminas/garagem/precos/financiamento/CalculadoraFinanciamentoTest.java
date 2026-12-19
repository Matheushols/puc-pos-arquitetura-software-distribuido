package br.pucminas.garagem.precos.financiamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;

class CalculadoraFinanciamentoTest {

    private static final BigDecimal TAXA = new BigDecimal("1.79");

    /** T05 and the table of section 18.3. */
    @Test
    void exemploDaSecao183() {
        Simulacao simulacao = CalculadoraFinanciamento.simular(reais("68900.00"), reais("20000.00"), 48, TAXA);
        assertThat(simulacao.valorFinanciado()).isEqualByComparingTo("48900.00");
        assertThat(simulacao.valorParcela()).isEqualByComparingTo("1526.88");
        assertThat(simulacao.totalPago()).isEqualByComparingTo("73290.03");
        assertThat(simulacao.juros()).isEqualByComparingTo("24390.03");
    }

    @Test
    void depoisDaQuedaDePreco() {
        assertThat(CalculadoraFinanciamento.simular(reais("66900.00"), reais("20000.00"), 48, TAXA).valorParcela())
                .isEqualByComparingTo("1464.43");
    }

    /** T06 and the edges of RN07. */
    @ParameterizedTest
    @CsvSource({"6890.00,48,false", "13779.99,48,false", "13780.00,48,true", "68900.00,48,false",
        "20000.00,11,false", "20000.00,12,true", "20000.00,60,true", "20000.00,61,false"})
    void entradaEPrazo(BigDecimal entrada, int parcelas, boolean valida) {
        if (valida) {
            CalculadoraFinanciamento.validar(reais("68900.00"), entrada, parcelas);
        } else {
            assertThatThrownBy(() -> CalculadoraFinanciamento.validar(reais("68900.00"), entrada, parcelas))
                    .isInstanceOf(ErroDeOperacao.class);
        }
    }

    @Test
    void taxaZeroDivideIgualmente() {
        assertThat(CalculadoraFinanciamento.simular(reais("12000.00"), reais("6000.00"), 12, BigDecimal.ZERO)
                .valorParcela()).isEqualByComparingTo("500.00");
    }

    private static BigDecimal reais(String valor) {
        return new BigDecimal(valor);
    }
}
