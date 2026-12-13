package br.pucminas.plantao.modelo.dados;

import java.time.Instant;
import java.util.UUID;

/** A patient who arrived and waits for triage. */
public record ItemTriagem(UUID atendimentoId, String senha, String nomeExibicao, Instant chegada) {
}
