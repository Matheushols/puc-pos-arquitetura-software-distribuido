package br.pucminas.pulso.financeiro.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraEncargosTest {

    private final CalculadoraEncargos calculadora = new CalculadoraEncargos(new BigDecimal("2.0"), new BigDecimal("1.0"));

    @Test
    @DisplayName("T23: 8 dias de atraso sobre 119,90: multa 2,40, juros 0,32, total 122,62")
    void t23OitoDiasDeAtraso() {
        Encargos encargos = calculadora.calcular(new BigDecimal("119.90"), 8);

        assertThat(encargos.multa()).isEqualByComparingTo("2.40");
        assertThat(encargos.juros()).isEqualByComparingTo("0.32");
        assertThat(encargos.total()).isEqualByComparingTo("122.62");
    }

    @Test
    @DisplayName("Sem atraso não há multa nem juros")
    void semAtraso() {
        Encargos encargos = calculadora.calcular(new BigDecimal("119.90"), 0);

        assertThat(encargos.total()).isEqualByComparingTo("119.90");
    }

    @Test
    @DisplayName("T22: vencimento no domingo, 10/01/2027, pago em 11/01: sem multa nem juros")
    void t22PagoNoPrimeiroDiaUtil() {
        Mensalidade mensalidade = Mensalidade.aberta(1L, 1042L, 3, LocalDate.of(2027, 1, 10), new BigDecimal("119.90"));

        long dias = mensalidade.diasDeAtraso(LocalDate.of(2027, 1, 11));

        assertThat(dias).isZero();
        assertThat(calculadora.calcular(mensalidade.getValor(), dias).total()).isEqualByComparingTo("119.90");
    }

    @Test
    @DisplayName("Seção 19: as taxas vêm da configuração")
    void taxasConfiguraveis() {
        CalculadoraEncargos outra = new CalculadoraEncargos(new BigDecimal("1.0"), new BigDecimal("2.0"));

        Encargos encargos = outra.calcular(new BigDecimal("100.00"), 15);

        assertThat(encargos.multa()).isEqualByComparingTo("1.00");
        assertThat(encargos.juros()).isEqualByComparingTo("1.00");
    }
}
