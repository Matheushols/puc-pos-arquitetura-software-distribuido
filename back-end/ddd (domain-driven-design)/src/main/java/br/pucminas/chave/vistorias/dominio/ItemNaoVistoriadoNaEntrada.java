package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-V02: the comparison is item by item with the entry inspection. */
public class ItemNaoVistoriadoNaEntrada extends ExcecaoDeDominio {

    public ItemNaoVistoriadoNaEntrada(String ambiente, String item) {
        super(Natureza.REGRA_VIOLADA,
                "O item " + item + " do ambiente " + ambiente + " não consta da vistoria de entrada");
    }
}
