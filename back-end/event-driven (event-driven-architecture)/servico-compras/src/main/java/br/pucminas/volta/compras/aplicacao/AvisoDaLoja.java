package br.pucminas.volta.compras.aplicacao;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The webhook body. {@code pedido} is the store's own order number (RN01). A purchase also needs the user and the
 * amount; {@code compradoEm} is optional and defaults to the moment the notice arrives.
 */
public record AvisoDaLoja(TipoAviso tipo, String pedido, UUID usuarioId, BigDecimal valor, Instant compradoEm,
                          String motivo) {

    private static final int MAXIMO_PEDIDO = 60;

    public AvisoDaLoja validado() {
        exigir(tipo != null, "Informe o tipo: COMPRA_FEITA, CONFIRMADA ou CANCELADA.");
        exigir(pedido != null && !pedido.isBlank() && pedido.length() <= MAXIMO_PEDIDO,
                "Informe o número do pedido da loja (até 60 caracteres).");
        if (tipo == TipoAviso.COMPRA_FEITA) {
            exigir(usuarioId != null, "Informe o usuarioId da compra.");
            exigir(valor != null && valor.signum() > 0 && valor.stripTrailingZeros().scale() <= 2,
                    "Informe um valor positivo com até 2 casas decimais.");
        }
        return this;
    }

    private static void exigir(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new AvisoInvalidoException(mensagem);
        }
    }
}
