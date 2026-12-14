package br.pucminas.chave.linguagem.locacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.event.annotation.DomainEvent;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The yearly rent review was applied: charges from the next competência on use the new value. */
@DomainEvent
public record AluguelReajustado(
        ContratoId contratoId,
        LocalDate data,
        Dinheiro valorAnterior,
        Dinheiro novoValor,
        String indice,
        BigDecimal percentual) {
}
