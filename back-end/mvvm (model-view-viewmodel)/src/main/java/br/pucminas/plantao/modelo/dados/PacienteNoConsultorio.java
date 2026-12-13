package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.StatusAtendimento;

import java.time.Instant;
import java.util.UUID;

/** The patient called to a room: still being called, or already in consultation. */
public record PacienteNoConsultorio(UUID atendimentoId, String senha, String nomeExibicao, StatusAtendimento status,
                                    Instant chamadoEm, Instant ultimaChamadaEm, int tentativas) {
}
