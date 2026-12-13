package br.pucminas.plantao.modelo.dados;

import java.time.Instant;
import java.util.UUID;

/** RN02: a red patient, shown in a strip of its own, without a queue timer. */
public record ItemEmergencia(UUID atendimentoId, String senha, String nomeExibicao, Instant desde) {
}
