package br.pucminas.volta.compras.dominio;

import br.pucminas.volta.eventos.compras.CompraConfirmada;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 14.1 and RN02, without Spring. */
class CompraTest {

    private static final Instant AGORA = Instant.parse("2026-12-05T13:10:00Z");
    private final LojaParceira passoFirme = new LojaParceira(UUID.randomUUID(), "Passo Firme Calçados",
            new BigDecimal("6.00"), new BigDecimal("40.00"), "cifrado");

    @Test
    void registradaLevaOsTermosDaLojaNoMomentoDaCompra() {
        Compra compra = novaCompra();

        var evento = compra.registrada(passoFirme);

        assertThat(evento.percentualLoja()).isEqualByComparingTo("6.00");
        assertThat(evento.tetoLoja()).isEqualByComparingTo("40.00");
        assertThat(evento.valor()).isEqualByComparingTo("399.90");
    }

    @Test
    void confirmarUmaVezPublicaEConfirmarDeNovoNaoTemEfeito() {
        Compra compra = novaCompra();

        CompraConfirmada confirmada = compra.confirmar(AGORA, false).orElseThrow();

        assertThat(confirmada.confirmadaEm()).isEqualTo(AGORA);
        assertThat(confirmada.automatica()).isFalse();
        assertThat(compra.status()).isEqualTo(StatusCompra.CONFIRMADA);
        assertThat(compra.confirmar(AGORA, false)).isEmpty();
    }

    @Test
    void confirmarUmaCompraCanceladaERecusado() {
        Compra compra = novaCompra();
        compra.cancelar("Produto devolvido", AGORA);

        assertThatThrownBy(() -> compra.confirmar(AGORA, false)).isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    void cancelarUmaCompraConfirmadaERecusado() {
        Compra compra = novaCompra();
        compra.confirmar(AGORA, true);

        assertThatThrownBy(() -> compra.cancelar("Arrependimento", AGORA)).isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    void cancelarDeNovoNaoTemEfeito() {
        Compra compra = novaCompra();

        assertThat(compra.cancelar("Produto devolvido", AGORA)).isPresent();
        assertThat(compra.cancelar("Produto devolvido", AGORA)).isEmpty();
    }

    private Compra novaCompra() {
        return Compra.registrar(passoFirme, "PF-88231", UUID.randomUUID(), new BigDecimal("399.90"), AGORA);
    }
}
