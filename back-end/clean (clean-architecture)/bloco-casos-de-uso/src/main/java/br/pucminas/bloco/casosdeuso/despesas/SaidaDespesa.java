package br.pucminas.bloco.casosdeuso.despesas;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.Competencia;

public interface SaidaDespesa extends SaidaComum {

    void apresentar(RespostaDespesa resposta);

    /** RN05: a forgotten expense goes to the next month. */
    void competenciaFechada(Competencia competencia);
}
