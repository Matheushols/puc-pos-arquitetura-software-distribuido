package br.pucminas.chave.linguagem.anuncios;

import br.pucminas.chave.comum.AnuncioId;
import org.jmolecules.event.annotation.DomainEvent;

/** The owner withdrew the ad: no new proposals. */
@DomainEvent
public record AnuncioRetirado(AnuncioId anuncioId) {
}
