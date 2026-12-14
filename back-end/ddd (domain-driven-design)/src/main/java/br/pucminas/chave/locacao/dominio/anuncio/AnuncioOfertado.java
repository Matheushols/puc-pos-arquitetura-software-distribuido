package br.pucminas.chave.locacao.dominio.anuncio;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;

/**
 * What Locação knows about an ad of the Anúncios context: just the id, the owner, the asking rent and whether
 * it takes proposals. A local copy kept up to date by events (customer/supplier, section 8).
 */
public record AnuncioOfertado(AnuncioId anuncioId, PessoaId proprietario, Dinheiro valorPedido, boolean disponivel) {
}
