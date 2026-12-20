package br.pucminas.balcao.pedidos.eventos;

import br.pucminas.balcao.pedidos.aplicacao.Pedidos.Cliente;
import br.pucminas.balcao.pedidos.dominio.ItemPedido;
import br.pucminas.balcao.pedidos.dominio.Pedido;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** The events of {@code balcao.pedidos} (contratos/asyncapi/pedidos.yaml). */
public final class Publicados {

    private Publicados() {
    }

    /** {@code clienteRef} is the CPF encrypted for Descontos; nobody else can read it (section 20). */
    public record PedidoCriado(UUID pedidoId, String codigoRetirada, int lojaId, String clienteNome,
                               String autorizado, String clienteRef, String cartao, BigDecimal total,
                               boolean descontoPendente, boolean pagoNaRetirada, List<ItemPedido> itens) {

        public static PedidoCriado de(Pedido pedido, Cliente cliente) {
            return new PedidoCriado(pedido.id(), pedido.codigoRetirada(), pedido.lojaId(), cliente.nome(),
                    cliente.autorizado(), cliente.referencia(), cliente.cartao(), pedido.total(),
                    pedido.descontoPendente(), pedido.pagoNaRetirada(), pedido.itens());
        }
    }

    public record CancelamentoSolicitado(UUID pedidoId, int lojaId) {
    }
}
