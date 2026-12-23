package br.coop.sol.compensacao.interno;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/** Port of the payment provider. Emitting the same unit and month again has to return the same charge. */
public interface GatewayDePagamento {

    List<Emitida> emitir(YearMonth mes, List<Pedido> pedidos);

    record Pedido(String numeroUc, BigDecimal valor) {
    }

    record Emitida(String numeroUc, String idExterno, String pix) {
    }
}
