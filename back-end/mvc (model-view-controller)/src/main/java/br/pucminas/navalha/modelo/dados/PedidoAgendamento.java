package br.pucminas.navalha.modelo.dados;

import java.time.LocalDateTime;

/** RF07: a booking from the public page. {@code profissionalId == null} means "any professional" (RN05). */
public record PedidoAgendamento(String slug, long servicoId, Long profissionalId, LocalDateTime inicio, DadosCliente cliente) {
}
