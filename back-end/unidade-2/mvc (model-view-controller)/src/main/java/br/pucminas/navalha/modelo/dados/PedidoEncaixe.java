package br.pucminas.navalha.modelo.dados;

import java.time.LocalDateTime;

/** RF12: a client fitted in at the counter by the manager, with no minimum notice (RN03). */
public record PedidoEncaixe(long profissionalId, long servicoId, LocalDateTime inicio, DadosCliente cliente) {
}
