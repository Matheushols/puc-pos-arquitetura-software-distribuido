package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.TipoTitulo;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TituloRequest(
        @NotNull Long contatoId,
        @NotNull TipoTitulo tipo,
        @NotBlank @Size(max = 200) String descricao,
        @NotBlank @Size(max = 80) String categoria,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal valor,
        @NotNull LocalDate vencimento) {
}
