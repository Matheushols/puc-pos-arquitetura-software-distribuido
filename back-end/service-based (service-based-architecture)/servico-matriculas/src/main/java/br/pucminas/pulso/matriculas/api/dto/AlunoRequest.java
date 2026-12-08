package br.pucminas.pulso.matriculas.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record AlunoRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotNull @Pattern(regexp = "[0-9]{11}", message = "deve ter 11 dígitos") String cpf,
        @NotBlank @Email @Size(max = 120) String email,
        @Size(max = 20) String telefone,
        @NotNull @Past LocalDate nascimento) {
}
