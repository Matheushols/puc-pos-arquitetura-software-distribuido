package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.Competencia;

public interface SaidaEmissao extends SaidaComum {

    void apresentar(RespostaEmissao resposta);

    /** Section 13.1: only a closed month is charged. */
    void competenciaNaoFechada(Competencia competencia);

    void cobrancasJaEmitidas(Competencia competencia);
}
