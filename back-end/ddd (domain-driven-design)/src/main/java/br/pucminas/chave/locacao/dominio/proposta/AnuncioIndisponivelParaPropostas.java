package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.ExcecaoDeDominio;
import br.pucminas.chave.comum.AnuncioId;

/** RN-A02: a rented or withdrawn ad takes no new proposals. */
public class AnuncioIndisponivelParaPropostas extends ExcecaoDeDominio {

    public AnuncioIndisponivelParaPropostas(AnuncioId anuncioId) {
        super(Natureza.CONFLITO, "O anúncio " + anuncioId + " não aceita propostas");
    }
}
