package br.pucminas.despacha.app.api.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Only the format is checked here (400); the general limits are a business rule of the core (RN01, 422). */
public record PacoteRequest(@NotNull Integer comprimentoCm, @NotNull Integer larguraCm, @NotNull Integer alturaCm,
                            @NotNull @Digits(integer = 6, fraction = 2) BigDecimal pesoRealKg) {
}
