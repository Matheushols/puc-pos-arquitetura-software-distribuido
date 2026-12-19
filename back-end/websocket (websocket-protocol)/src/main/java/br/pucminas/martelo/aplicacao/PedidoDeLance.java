package br.pucminas.martelo.aplicacao;

import java.math.BigDecimal;
import java.util.UUID;

/** {@code usuarioId} comes from the authenticated connection, never from the message. */
public record PedidoDeLance(UUID usuarioId, String leilao, int lote, BigDecimal valor, String idCliente,
                            Long seqConhecida) {
}
