package br.pucminas.pulso.financeiro.api.dto;

import java.time.LocalDate;

/** Front desk payment. Without a date, it was paid today. */
public record PagamentoManualRequest(LocalDate pagoEm) {
}
