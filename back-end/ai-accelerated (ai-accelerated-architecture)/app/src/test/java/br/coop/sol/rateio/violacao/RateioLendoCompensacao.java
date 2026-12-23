package br.coop.sol.rateio.violacao;

import br.coop.sol.compensacao.interno.RepositorioDeCobrancas;

/** What T11 has to refuse. It only exists in the tests. */
class RateioLendoCompensacao {

    private final RepositorioDeCobrancas cobrancas;

    RateioLendoCompensacao(RepositorioDeCobrancas cobrancas) {
        this.cobrancas = cobrancas;
    }

    boolean jaCobrou(String idExterno) {
        return cobrancas.existe(idExterno);
    }
}
