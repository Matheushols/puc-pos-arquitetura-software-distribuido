package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** The proposal was already accepted, refused, expired or closed. */
public class PropostaNaoEstaEmNegociacao extends ExcecaoDeDominio {

    public PropostaNaoEstaEmNegociacao(StatusProposta status) {
        super(Natureza.CONFLITO, "A proposta está " + status);
    }
}
