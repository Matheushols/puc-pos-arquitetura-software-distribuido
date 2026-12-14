package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L04: the analysis needs the tenant's own income. */
public class RendaDoInquilinoAusente extends ExcecaoDeDominio {

    public RendaDoInquilinoAusente() {
        super(Natureza.REGRA_VIOLADA, "Informe a renda do inquilino");
    }
}
