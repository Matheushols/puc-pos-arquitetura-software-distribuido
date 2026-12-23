package br.coop.sol.compensacao.interno;

import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.util.List;

/** The charge is simulated in the MVP (section 1.3). The id comes from the unit and month, so it never repeats. */
@Component
class GatewaySimulado implements GatewayDePagamento {

    @Override
    public List<Emitida> emitir(YearMonth mes, List<Pedido> pedidos) {
        return pedidos.stream().map(pedido -> emitir(mes, pedido)).toList();
    }

    private static Emitida emitir(YearMonth mes, Pedido pedido) {
        String id = "sol-" + mes + "-" + pedido.numeroUc();
        return new Emitida(pedido.numeroUc(), id, "PIX-SIMULADO|" + id + "|" + pedido.valor().toPlainString());
    }
}
