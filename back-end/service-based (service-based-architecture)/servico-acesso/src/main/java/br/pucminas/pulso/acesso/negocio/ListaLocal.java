package br.pucminas.pulso.acesso.negocio;

import br.pucminas.pulso.acesso.dominio.SituacaoAcesso;

import java.time.Instant;
import java.util.List;

/** RN14: the students a turnstile may let in while offline, and when the list was made. */
public record ListaLocal(String catraca, Long unidadeId, Instant geradaEm, List<SituacaoAcesso> alunos) {
}
