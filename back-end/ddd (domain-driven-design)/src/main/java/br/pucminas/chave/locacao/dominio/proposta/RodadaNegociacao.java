package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

import java.time.Instant;

/** One offer of the negotiation, identified by its number inside the proposal. Never changes once made. */
@Entity
public record RodadaNegociacao(@Identity int numero, Lado autor, Dinheiro valor, Instant em, Instant validaAte) {

    public boolean expiradaEm(Instant agora) {
        return agora.isAfter(validaAte);
    }
}
