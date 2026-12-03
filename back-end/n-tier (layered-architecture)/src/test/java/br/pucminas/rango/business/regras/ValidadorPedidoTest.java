package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.ItemIndisponivelException;
import br.pucminas.rango.business.excecao.PedidoMinimoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Restaurante;
import org.junit.jupiter.api.Test;

import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static br.pucminas.rango.DadosDeTeste.smashDuplo;
import static br.pucminas.rango.DadosDeTeste.sushiKaze;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidadorPedidoTest {

    private final ValidadorPedido validador = new ValidadorPedido();
    private final Restaurante brasa = comId(brasaBurger(), 1L);
    private final ItemCardapio smash = comId(smashDuplo(brasa), 1L);

    @Test
    void aceitaItemDisponivelDoRestauranteComQuantidadeValida() {
        assertThatCode(() -> validador.validarItem(smash, brasa, 20, "x".repeat(140))).doesNotThrowAnyException();
    }

    @Test
    void recusaItemDeOutroRestaurante() { // T12
        Restaurante sushi = comId(sushiKaze(), 2L);

        assertThatThrownBy(() -> validador.validarItem(smash, sushi, 1, null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O item Smash Duplo não pertence ao restaurante Sushi Kaze.");
    }

    @Test
    void recusaItemEsgotado() { // T13
        smash.alterarDisponibilidade(false);

        assertThatThrownBy(() -> validador.validarItem(smash, brasa, 1, null))
                .isInstanceOf(ItemIndisponivelException.class);
    }

    @Test
    void recusaQuantidadeForaDosLimites() {
        assertThatThrownBy(() -> validador.validarItem(smash, brasa, 0, null)).isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> validador.validarItem(smash, brasa, 21, null)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void recusaObservacaoLongaDemais() {
        assertThatThrownBy(() -> validador.validarItem(smash, brasa, 1, "x".repeat(141)))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void recusaPedidoSemItens() {
        assertThatThrownBy(() -> validador.validarQuantidadeDeItens(0)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void recusaSubtotalAbaixoDoMinimo() { // T11
        assertThatThrownBy(() -> validador.validarPedidoMinimo(dinheiro("24.99"), dinheiro("25.00")))
                .isInstanceOf(PedidoMinimoException.class)
                .hasMessage("O pedido mínimo é R$ 25,00 e o subtotal é R$ 24,99.");
        assertThatCode(() -> validador.validarPedidoMinimo(dinheiro("25.00"), dinheiro("25.00")))
                .doesNotThrowAnyException();
    }

    @Test
    void recusaTrocoMenorQueOTotal() { // T14
        assertThatThrownBy(() -> validador.validarTroco(FormaPagamento.DINHEIRO, dinheiro("50.00"), dinheiro("87.87")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O troco para R$ 50,00 é menor que o total de R$ 87,87.");
    }

    @Test
    void aceitaTrocoAusenteOuSuficiente() {
        assertThatCode(() -> validador.validarTroco(FormaPagamento.DINHEIRO, null, dinheiro("87.87")))
                .doesNotThrowAnyException();
        assertThatCode(() -> validador.validarTroco(FormaPagamento.DINHEIRO, dinheiro("87.87"), dinheiro("87.87")))
                .doesNotThrowAnyException();
    }
}
