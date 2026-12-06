package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.TipoContato;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ContatoRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotNull TipoContato tipo,
        @NotEmpty List<@NotBlank @Size(max = 120) String> nomesNoExtrato) {
}
