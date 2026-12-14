package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** An inspection goes through at least one room. */
public class VistoriaSemAmbientes extends ExcecaoDeDominio {

    public VistoriaSemAmbientes() {
        super(Natureza.REGRA_VIOLADA, "Informe ao menos um ambiente");
    }
}
