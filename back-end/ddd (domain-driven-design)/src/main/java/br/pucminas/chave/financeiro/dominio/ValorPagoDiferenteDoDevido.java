package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-F03: the amount paid must be the rent plus the late charges of the payment day. */
public class ValorPagoDiferenteDoDevido extends ExcecaoDeDominio {

    public ValorPagoDiferenteDoDevido(Dinheiro pago, Dinheiro devido) {
        super(Natureza.REGRA_VIOLADA, "Pago " + pago.formatado() + ", devido " + devido.formatado());
    }
}
