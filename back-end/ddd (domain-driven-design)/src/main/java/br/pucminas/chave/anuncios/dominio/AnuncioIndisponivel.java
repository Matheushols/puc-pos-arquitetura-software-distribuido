package br.pucminas.chave.anuncios.dominio;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-A02: the ad is not in a state that allows the operation. */
public class AnuncioIndisponivel extends ExcecaoDeDominio {

    public AnuncioIndisponivel(AnuncioId id, StatusAnuncio status) {
        super(Natureza.CONFLITO, "O anúncio " + id + " está " + status);
    }
}
