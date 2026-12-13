package br.pucminas.plantao.apresentacao.fila;

import br.pucminas.plantao.modelo.entidades.Cor;

import java.util.UUID;

/** RN06: a patient due for reassessment, as the panel and the triage screen list them. */
public record AlertaViewModel(UUID atendimentoId, String senha, String nomeExibicao, Cor cor, String texto) {
}
