package br.pucminas.bloco.casosdeuso.contas;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.Competencia;

public interface SaidaPrestacaoDeContas extends SaidaComum {

    void apresentar(RespostaPrestacaoDeContas resposta);

    void competenciaNaoFechada(Competencia competencia);
}
