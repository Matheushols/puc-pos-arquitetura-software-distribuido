package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.Sentido;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Without a priority, the rule goes to the end of the list. */
public record RegraRequest(
        @NotBlank @Size(max = 120) String texto,
        @NotNull Sentido sentido,
        @NotBlank @Size(max = 80) String categoria,
        @Min(1) Integer prioridade,
        boolean registrarSemTitulo) {
}
