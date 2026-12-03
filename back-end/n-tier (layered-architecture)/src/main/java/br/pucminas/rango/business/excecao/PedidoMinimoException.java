package br.pucminas.rango.business.excecao;

import java.math.BigDecimal;

public class PedidoMinimoException extends RegraNegocioException {

    public PedidoMinimoException(BigDecimal pedidoMinimo, BigDecimal subtotal) {
        super("O pedido mínimo é %s e o subtotal é %s."
                .formatted(Formatos.reais(pedidoMinimo), Formatos.reais(subtotal)));
    }
}
