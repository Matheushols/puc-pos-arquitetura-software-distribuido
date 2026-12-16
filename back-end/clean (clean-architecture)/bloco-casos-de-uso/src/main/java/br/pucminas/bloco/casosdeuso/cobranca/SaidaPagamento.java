package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Dinheiro;

public interface SaidaPagamento extends SaidaComum {

    void apresentar(RespostaPagamento resposta);

    /** A repeated webhook: nothing changes. */
    void cobrancaJaPaga(CobrancaId cobranca);

    void pagamentoDivergente(Dinheiro devido);
}
