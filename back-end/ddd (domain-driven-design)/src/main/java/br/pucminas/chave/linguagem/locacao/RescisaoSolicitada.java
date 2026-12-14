package br.pucminas.chave.linguagem.locacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.LocalDate;

/** The tenant will leave before the end of the lease, on {@code devolucao}, owing {@code multa}. */
@DomainEvent
public record RescisaoSolicitada(ContratoId contratoId, LocalDate devolucao, Dinheiro multa, String motivo) {
}
