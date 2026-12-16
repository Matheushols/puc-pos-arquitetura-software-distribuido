package br.pucminas.hospeda.dominio;

import java.math.BigDecimal;
import java.time.Instant;

public record Cancelamento(Instant em, BigDecimal multa, String motivo, String solicitante) {
}
