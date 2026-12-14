package br.pucminas.chave.anuncios.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-A01: a home can only have one active ad. */
public class ImovelJaAnunciado extends ExcecaoDeDominio {

    public ImovelJaAnunciado() {
        super(Natureza.CONFLITO, "Este imóvel já tem um anúncio ativo");
    }
}
