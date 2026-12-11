package br.pucminas.aval.fluxo;

import br.pucminas.aval.api.clientes.DadosCliente;

import java.math.BigDecimal;
import java.util.UUID;

/** Input of the flow. It goes to the Temporal history encrypted by {@link CodecCifrado} (section 17). */
public record PedidoConcessao(UUID pedidoId, DadosCliente cliente, BigDecimal valor, int prazoMeses, BigDecimal renda,
                              String chavePix) {
}
