package br.pucminas.chave.locacao.dominio.portas;

import br.pucminas.chave.locacao.dominio.contrato.IndiceReajuste;
import br.pucminas.chave.locacao.dominio.contrato.PercentualAcumulado;

import java.time.YearMonth;

/**
 * Port of the domain, implemented by the anticorruption layer (section 8): the index accumulated over the 12
 * months that end in {@code ultimoMes}. Nothing of the external format enters the domain.
 */
public interface FonteIndices {

    PercentualAcumulado acumulado12Meses(IndiceReajuste indice, YearMonth ultimoMes);
}
