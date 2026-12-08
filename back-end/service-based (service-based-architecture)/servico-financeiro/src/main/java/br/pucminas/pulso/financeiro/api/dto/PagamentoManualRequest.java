package br.pucminas.pulso.financeiro.api.dto;

import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

/** Front desk payment. Without a date, it was paid today. */
public record PagamentoManualRequest(@PastOrPresent LocalDate pagoEm) {
}
