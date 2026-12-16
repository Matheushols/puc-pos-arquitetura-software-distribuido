package br.pucminas.hospeda.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The rate of one night, frozen when the booking was made (RN05). */
public record DiariaReservada(LocalDate noite, BigDecimal tarifa) {
}
