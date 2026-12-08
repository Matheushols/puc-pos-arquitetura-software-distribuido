package br.pucminas.pulso.financeiro.dominio;

import java.time.Instant;

/** RF15: a blocked student who still came in during the tolerance days. */
public record InadimplenteFrequente(Long alunoId, String nome, Instant bloqueadoDesde, long passagensLiberadas) {
}
