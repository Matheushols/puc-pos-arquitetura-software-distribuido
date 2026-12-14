package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** Only a repair just noted, of an inspection still open, can be disputed. */
public class ReparoNaoContestavel extends ExcecaoDeDominio {

    public ReparoNaoContestavel() {
        super(Natureza.CONFLITO, "Este reparo não pode mais ser contestado");
    }
}
