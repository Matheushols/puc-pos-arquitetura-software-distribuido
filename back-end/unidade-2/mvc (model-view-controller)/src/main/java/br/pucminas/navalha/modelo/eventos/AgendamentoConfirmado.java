package br.pucminas.navalha.modelo.eventos;

/** Published when a booking becomes CONFIRMADO: right away, or when the deposit is paid. */
public record AgendamentoConfirmado(long agendamentoId) {
}
