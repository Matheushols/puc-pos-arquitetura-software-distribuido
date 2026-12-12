package br.pucminas.navalha.modelo.eventos;

/** Published when the client cancels through the link, free or counted as a no-show. */
public record AgendamentoCancelado(long agendamentoId) {
}
