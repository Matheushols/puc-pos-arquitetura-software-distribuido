package br.pucminas.chave.linguagem.locacao;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.LocalDate;

/** The lease is over: exit inspection done and deposit settled. */
@DomainEvent
public record ContratoEncerrado(ContratoId contratoId, AnuncioId anuncioId, LocalDate data) {
}
