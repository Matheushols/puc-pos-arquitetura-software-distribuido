package br.pucminas.balcao.estoque.comandos;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SaldoLojaTest {

    @Test
    void t04AUltimaUnidadeEDeSeguranca() {
        assertThat(saldo(1, 0, 0).disponivel()).isZero();
        assertThat(saldo(1, 0, 0).atende(1)).isFalse();
    }

    @Test
    void t05DisponivelDescontaReservasESeguranca() {
        assertThat(saldo(7, 1, 0).disponivel()).isEqualTo(5);
    }

    @Test
    void t19ReservaDoCaminhoAntigoTambemConta() {
        assertThat(saldo(7, 1, 2).disponivel()).isEqualTo(3);
    }

    @Test
    void negativoNaoApareceParaOApp() {
        assertThat(saldo(1, 2, 0).disponivel()).isEqualTo(-2);
        assertThat(saldo(1, 2, 0).disponivelParaOApp()).isZero();
    }

    @Test
    void naoReservaMaisDoQueODisponivel() {
        assertThat(saldo(7, 1, 0).reservar(5).disponivel()).isZero();
        assertThatThrownBy(() -> saldo(7, 1, 0).reservar(6)).isInstanceOf(IllegalStateException.class);
    }

    private static SaldoLoja saldo(int fisico, int app, int legado) {
        return new SaldoLoja("7891000100103", 12, fisico, app, legado, 1, 0, 0);
    }
}
