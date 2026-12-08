package br.pucminas.volta.carteira.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** RN10-RN12 without Spring (T20 at domain level). */
class SaldoERegrasDeSaqueTest {

    private final RegrasDeSaque regras = new RegrasDeSaque(new BigDecimal("20.0"));

    @Test
    void oSaldoEOResultadoDoExtrato() {
        Saldo saldo = Saldo.doExtrato(Map.of(
                TipoLancamento.CASHBACK_PENDENTE, new BigDecimal("77.19"),
                TipoLancamento.CASHBACK_LIBERADO, new BigDecimal("23.99"),
                TipoLancamento.CASHBACK_ESTORNADO, new BigDecimal("9.96"),
                TipoLancamento.BONUS_INDICACAO, new BigDecimal("10.00"),
                TipoLancamento.SAQUE, new BigDecimal("30.00"),
                TipoLancamento.SAQUE_ESTORNO, new BigDecimal("30.00")), 9);

        assertThat(saldo.disponivel()).isEqualByComparingTo("33.99");
        assertThat(saldo.pendente()).isEqualByComparingTo("43.24");
        assertThat(saldo.versao()).isEqualTo(9);
    }

    @Test
    void saqueAbaixoDoMinimoERecusado() {
        assertThatThrownBy(() -> regras.validar(new BigDecimal("19.99"), saldo("100.00"), false))
                .isInstanceOf(SaqueRecusadoException.class).hasMessage("O saque mínimo é de R$ 20,00.");
    }

    @Test
    void saqueAcimaDoDisponivelERecusado() {
        assertThatThrownBy(() -> regras.validar(new BigDecimal("50.01"), saldo("50.00"), false))
                .isInstanceOf(SaqueRecusadoException.class).hasMessageContaining("saldo disponível");
    }

    @Test
    void saqueComMaisDeDuasCasasERecusado() {
        assertThatThrownBy(() -> regras.validar(new BigDecimal("20.001"), saldo("50.00"), false))
                .isInstanceOf(SaqueRecusadoException.class);
    }

    @Test
    void umSaquePorVez() {
        assertThatThrownBy(() -> regras.validar(new BigDecimal("20.00"), saldo("50.00"), true))
                .isInstanceOf(SaqueEmAndamentoException.class);
    }

    @Test
    void exatamenteOMinimoEOSaldoTodoPodem() {
        regras.validar(new BigDecimal("20.00"), saldo("20.00"), false);
    }

    private static Saldo saldo(String disponivel) {
        return new Saldo(new BigDecimal(disponivel), BigDecimal.ZERO, 1);
    }
}
