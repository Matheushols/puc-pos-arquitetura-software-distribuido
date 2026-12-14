package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L04: the tenant's income may be added to that of at most one co-applicant. */
public class CorresponsaveisDemais extends ExcecaoDeDominio {

    public CorresponsaveisDemais() {
        super(Natureza.REGRA_VIOLADA, "Só é possível somar a renda de um corresponsável");
    }
}
