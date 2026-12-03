package br.pucminas.rango.business.regras;

import br.pucminas.rango.business.excecao.Formatos;
import br.pucminas.rango.business.excecao.ItemIndisponivelException;
import br.pucminas.rango.business.excecao.PedidoMinimoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Restaurante;

import java.math.BigDecimal;

/** Order composition rules: RN03 and RN04 (items), RN06 (minimum order) and RN14 (cash change). */
public final class ValidadorPedido {

    private static final int QUANTIDADE_MINIMA = 1;
    private static final int QUANTIDADE_MAXIMA = 20;
    private static final int OBSERVACAO_MAXIMA = 140;

    public void validarQuantidadeDeItens(int quantidadeDeItens) {
        if (quantidadeDeItens < 1) {
            throw new RegraNegocioException("O pedido precisa ter pelo menos um item.");
        }
    }

    public void validarItem(ItemCardapio item, Restaurante restaurante, int quantidade, String observacao) {
        if (!item.pertenceAo(restaurante)) {
            throw new RegraNegocioException("O item %s não pertence ao restaurante %s."
                    .formatted(item.getNome(), restaurante.getNome()));
        }
        if (!item.isDisponivel()) {
            throw new ItemIndisponivelException(item.getNome());
        }
        if (quantidade < QUANTIDADE_MINIMA || quantidade > QUANTIDADE_MAXIMA) {
            throw new RegraNegocioException("A quantidade de %s deve estar entre %d e %d."
                    .formatted(item.getNome(), QUANTIDADE_MINIMA, QUANTIDADE_MAXIMA));
        }
        if (observacao != null && observacao.length() > OBSERVACAO_MAXIMA) {
            throw new RegraNegocioException("A observação deve ter até %d caracteres.".formatted(OBSERVACAO_MAXIMA));
        }
    }

    public void validarPedidoMinimo(BigDecimal subtotal, BigDecimal pedidoMinimo) {
        if (subtotal.compareTo(pedidoMinimo) < 0) {
            throw new PedidoMinimoException(pedidoMinimo, subtotal);
        }
    }

    public void validarTroco(FormaPagamento forma, BigDecimal trocoPara, BigDecimal total) {
        if (forma == FormaPagamento.DINHEIRO && trocoPara != null && trocoPara.compareTo(total) < 0) {
            throw new RegraNegocioException("O troco para %s é menor que o total de %s."
                    .formatted(Formatos.reais(trocoPara), Formatos.reais(total)));
        }
    }
}
