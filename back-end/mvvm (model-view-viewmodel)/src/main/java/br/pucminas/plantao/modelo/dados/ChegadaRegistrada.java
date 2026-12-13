package br.pucminas.plantao.modelo.dados;

import java.util.UUID;

/** The ticket the reception hands to the patient. */
public record ChegadaRegistrada(UUID atendimentoId, String senha) {
}
