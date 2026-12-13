package br.pucminas.plantao.modelo.dados;

import java.time.LocalDate;
import java.util.UUID;

/** A patient found by CPF at the reception, to avoid typing the data again. */
public record PacienteEncontrado(UUID pacienteId, String nome, String nomeSocial, LocalDate nascimento, String cns) {
}
