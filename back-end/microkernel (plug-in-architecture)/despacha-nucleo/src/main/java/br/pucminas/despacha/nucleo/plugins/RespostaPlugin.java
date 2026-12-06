package br.pucminas.despacha.nucleo.plugins;

import br.pucminas.despacha.nucleo.dominio.StatusResultado;
import br.pucminas.despacha.spi.ResultadoCotacao;

/**
 * What came back from one plugin in a parallel quote.
 *
 * @param resultado the plugin's answer; only present when the status is ATENDE or NAO_ATENDE
 */
public record RespostaPlugin(PluginCarregado plugin, StatusResultado status, ResultadoCotacao resultado,
                             long duracaoMs) {
}
