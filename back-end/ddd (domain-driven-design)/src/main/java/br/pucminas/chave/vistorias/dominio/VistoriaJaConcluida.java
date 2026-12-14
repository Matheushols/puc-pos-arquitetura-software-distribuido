package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** A concluded inspection does not change; a disputed repair is resolved apart. */
public class VistoriaJaConcluida extends ExcecaoDeDominio {

    public VistoriaJaConcluida() {
        super(Natureza.CONFLITO, "A vistoria já foi concluída");
    }
}
