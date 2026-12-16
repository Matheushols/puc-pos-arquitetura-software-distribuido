package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.StatusReserva;

import java.time.LocalDate;

/** RN13: the fee goes to the next charge of the unit. */
public record RespostaReserva(ReservaId id, String unidade, AreaComum area, LocalDate dia, StatusReserva status,
                              Dinheiro taxa) {
}
