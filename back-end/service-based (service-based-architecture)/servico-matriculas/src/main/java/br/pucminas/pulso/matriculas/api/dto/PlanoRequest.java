package br.pucminas.pulso.matriculas.api.dto;

import br.pucminas.pulso.matriculas.dominio.Abrangencia;
import br.pucminas.pulso.matriculas.dominio.FaixaHorario;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

public record PlanoRequest(
        @NotBlank @Size(max = 80) String nome,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal valorMensal,
        @Min(0) @Max(36) int mesesFidelidade,
        @NotNull Abrangencia abrangencia,
        @NotNull FaixaHorario faixaHorario,
        @NotEmpty Set<@NotNull Long> unidadeIds) {
}
