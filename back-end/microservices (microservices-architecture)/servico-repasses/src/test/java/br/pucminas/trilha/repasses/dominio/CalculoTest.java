package br.pucminas.trilha.repasses.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** The numbers of section 17. */
class CalculoTest {

    @Test
    void t06VendaDe197GeraProvisorioDe132e38() {
        assertThat(Calculo.repasseDaVenda(new BigDecimal("197.00"))).isEqualByComparingTo("132.38");
    }

    @Test
    void t07FundoDeDezembroEParteDoPaulo() {
        BigDecimal fundo = Calculo.fundo(new BigDecimal("49.90").multiply(BigDecimal.valueOf(5000)));
        assertThat(fundo).isEqualByComparingTo("119760.00");
        assertThat(Calculo.parteNoFundo(fundo, 36_000, 1_200_000)).isEqualByComparingTo("3592.80");
        assertThat(Calculo.parteNoFundo(fundo, 560, 1_200_000)).as("os minutos da Beatriz")
                .isEqualByComparingTo("55.89");
    }

    @Test
    void totalDeDezembroDoPaulo() {
        BigDecimal fundo = Calculo.fundo(new BigDecimal("249500.00"));
        BigDecimal vendas = Calculo.repasseDaVenda(new BigDecimal("197.00")).multiply(BigDecimal.valueOf(3));
        assertThat(Calculo.parteNoFundo(fundo, 36_000, 1_200_000).add(vendas)).isEqualByComparingTo("3989.94");
    }

    @Test
    void semMinutosNoMesNinguemRecebeDoFundo() {
        assertThat(Calculo.parteNoFundo(new BigDecimal("100.00"), 0, 0)).isEqualByComparingTo("0");
    }
}
