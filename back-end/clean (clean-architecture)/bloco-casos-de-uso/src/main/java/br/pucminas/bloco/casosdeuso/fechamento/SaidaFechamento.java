package br.pucminas.bloco.casosdeuso.fechamento;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Razao;

/**
 * The output boundary of {@link FecharMesERatear}. Each input adapter brings its own implementation and decides
 * the format: JSON for the API, a text table for the terminal, a log line for the scheduler.
 */
public interface SaidaFechamento extends SaidaComum {

    void apresentar(RespostaFechamento resposta);

    /** RN05: a month is closed only once. */
    void competenciaJaFechada(Competencia competencia);

    /** A month that has not begun cannot be closed. */
    void competenciaAindaNaoComecou(Competencia competencia);

    /** RN01: the units registered do not add up to 1. */
    void fracoesInvalidas(Razao soma);
}
