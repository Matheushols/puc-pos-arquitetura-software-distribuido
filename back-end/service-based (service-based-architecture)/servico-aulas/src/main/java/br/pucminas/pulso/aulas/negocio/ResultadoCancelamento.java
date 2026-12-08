package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Reserva;

import java.util.Optional;

/** A cancelled reservation, whether it counted as an absence, and who got the spot from the waiting list. */
public record ResultadoCancelamento(Reserva cancelada, boolean contouFalta, Optional<Reserva> promovida) {
}
