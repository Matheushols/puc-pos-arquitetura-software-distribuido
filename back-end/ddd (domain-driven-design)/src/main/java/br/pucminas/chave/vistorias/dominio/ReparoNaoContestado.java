package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** Only a disputed repair is resolved. */
public class ReparoNaoContestado extends ExcecaoDeDominio {

    public ReparoNaoContestado() {
        super(Natureza.CONFLITO, "Este reparo não está em contestação");
    }
}
