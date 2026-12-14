package br.pucminas.chave.linguagem.vistorias;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.event.annotation.DomainEvent;

/** A disputed repair was upheld after the deposit was already settled: Financeiro charges it separately. */
@DomainEvent
public record ReparoMantidoAposContestacao(ContratoId contratoId, String descricao, Dinheiro orcamento) {
}
