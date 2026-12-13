package br.pucminas.plantao.apresentacao.fila;

import java.util.UUID;

/** RN02: a red patient in the emergency-room strip, without a queue timer. */
public record LinhaEmergenciaViewModel(UUID atendimentoId, String senha, String nomeExibicao, String desde) {
}
