package br.pucminas.hospeda.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Tarifa(LocalDate noite, BigDecimal valor) {
}
