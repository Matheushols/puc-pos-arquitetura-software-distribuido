package br.pucminas.aval.api.simulador;

import java.math.BigDecimal;
import java.time.LocalDate;

/** @param dataLiberacao the day the money is released: due dates and IOF days count from it (RN09, RN12) */
public record ParametrosOferta(BigDecimal valor, int prazoMeses, BigDecimal taxaMensal, LocalDate dataLiberacao) {
}
