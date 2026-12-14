package br.pucminas.chave.linguagem.financeiro;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.LocalDate;

/** The deposit was settled (RN-F05): the balance was returned, or the difference was charged. */
@DomainEvent
public record CaucaoAcertada(
        ContratoId contratoId,
        Dinheiro debitos,
        Dinheiro devolvido,
        Dinheiro cobrado,
        LocalDate data) {
}
