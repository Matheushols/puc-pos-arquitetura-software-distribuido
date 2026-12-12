package br.pucminas.navalha.modelo.dados;

import java.time.LocalDateTime;

/** RF05: a block in the salon's local time. */
public record NovoBloqueio(long profissionalId, LocalDateTime inicio, LocalDateTime fim, String motivo) {
}
