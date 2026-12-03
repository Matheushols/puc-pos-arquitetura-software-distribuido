package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.TipoCupom;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.Instant;

public record CupomRequest(
        @NotNull @Pattern(regexp = "[A-Za-z0-9]{3,30}", message = "deve ter de 3 a 30 letras ou dígitos") String codigo,
        @NotNull TipoCupom tipo,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal valor,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal valorMaximoDesconto,
        @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal pedidoMinimo,
        @NotNull @Future Instant validoAte,
        @NotNull @Positive Integer limiteUsos) {
}
