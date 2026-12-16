package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.dominio.Hospede;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public record HospedeDTO(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 120) String email,
        @Size(max = 30) String telefone,
        @JsonFormat(pattern = "HH:mm") LocalTime chegadaPrevista,
        @Size(max = 500) String observacoes) {

    public Hospede paraDominio() {
        return new Hospede(nome.trim(), email.trim(), telefone, chegadaPrevista, observacoes);
    }

    public static HospedeDTO de(Hospede hospede) {
        return new HospedeDTO(hospede.nome(), hospede.email(), hospede.telefone(), hospede.chegadaPrevista(),
                hospede.observacoes());
    }
}
