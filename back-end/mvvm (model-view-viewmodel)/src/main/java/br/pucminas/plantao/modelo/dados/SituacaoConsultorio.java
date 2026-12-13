package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.EstadoConsultorio;

import java.util.UUID;

/** A room and, when busy, who is in it ({@code paciente} is null otherwise). */
public record SituacaoConsultorio(UUID id, String nome, EstadoConsultorio estado, PacienteNoConsultorio paciente) {
}
