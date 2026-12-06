package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import br.pucminas.lastro.pipeline.nucleo.Produtor;

/**
 * A producer of raw entries. The file is checked when the reader is created, so a bad file is
 * refused synchronously, before the asynchronous pipeline starts.
 */
public interface LeitorExtrato extends Produtor<LancamentoBruto> {

    CabecalhoExtrato cabecalho();
}
