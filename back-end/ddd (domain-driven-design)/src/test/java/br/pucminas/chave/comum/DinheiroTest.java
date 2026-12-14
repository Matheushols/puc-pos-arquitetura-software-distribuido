package br.pucminas.chave.comum;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DinheiroTest {

    @Test
    void t01DinheiroComTresCasasEhRecusado() {
        assertThatThrownBy(() -> Dinheiro.de("10.123")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void zerosAMaisNaoContamComoCasas() {
        assertThat(Dinheiro.de("10.100")).isEqualTo(Dinheiro.de("10.10"));
    }

    @Test
    void arredondaUmaVezSoNoFimDaProporcao() {
        // RN-F01 of the example: 2.800,00 x 17 / 31.
        assertThat(Dinheiro.de("2800.00").proporcional(17, 31)).isEqualTo(Dinheiro.de("1535.48"));
    }

    @Test
    void percentualArredondaParaCima() {
        assertThat(Dinheiro.de("3226.40").percentual(BigDecimal.valueOf(8))).isEqualTo(Dinheiro.de("258.11"));
    }

    @Test
    void formataEmReais() {
        assertThat(Dinheiro.de("2926.00").formatado()).contains("2.926,00");
    }
}
