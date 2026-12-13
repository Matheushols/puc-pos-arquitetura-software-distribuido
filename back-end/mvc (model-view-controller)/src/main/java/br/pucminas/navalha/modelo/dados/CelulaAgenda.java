package br.pucminas.navalha.modelo.dados;

import java.util.List;

/** A 10-minute cell; {@code agendamentos} are the bookings that start inside it. */
public record CelulaAgenda(TipoCelula tipo, List<LinhaAgenda> agendamentos, String motivo) {
}
