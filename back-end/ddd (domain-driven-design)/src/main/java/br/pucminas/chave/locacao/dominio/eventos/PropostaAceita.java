package br.pucminas.chave.locacao.dominio.eventos;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.Instant;

/** Internal to Locação: the other proposals of the ad are closed in their own transactions (RN-L03). */
@DomainEvent
public record PropostaAceita(PropostaId propostaId, AnuncioId anuncioId, Dinheiro valorAcordado, Instant em) {
}
