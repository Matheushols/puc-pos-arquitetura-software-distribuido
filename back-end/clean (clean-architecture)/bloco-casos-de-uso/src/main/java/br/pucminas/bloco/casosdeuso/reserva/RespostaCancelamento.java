package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.StatusReserva;

import java.time.LocalDate;

/**
 * RN14. {@code taxaMantida} is zero when the cancellation is free; {@code estornoNoProximoBoleto} says the fee had
 * already been billed and comes back as a credit.
 */
public record RespostaCancelamento(ReservaId id, AreaComum area, LocalDate dia, StatusReserva status,
                                   Dinheiro taxaMantida, boolean estornoNoProximoBoleto) {
}
