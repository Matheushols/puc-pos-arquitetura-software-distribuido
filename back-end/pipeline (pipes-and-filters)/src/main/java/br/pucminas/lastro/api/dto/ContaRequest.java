package br.pucminas.lastro.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ContaRequest(
        @NotBlank @Size(max = 80) String apelido,
        @NotBlank @Size(max = 10) String codigoBanco,
        @NotBlank @Size(max = 10) String agencia,
        @NotBlank @Size(max = 20) String numero,
        @Valid LayoutCsvDto layoutCsv) {
}
