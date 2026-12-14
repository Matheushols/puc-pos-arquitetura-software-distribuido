package br.pucminas.chave.linguagem.locacao;

import br.pucminas.chave.comum.ContratoId;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.LocalDate;

/** The lease is ending without renewal: the home is returned on {@code devolucao}, without a penalty. */
@DomainEvent
public record FimDoPrazoAlcancado(ContratoId contratoId, LocalDate devolucao) {
}
