package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.MetricaFiltro;

import java.util.List;

/** An import with what the API shows next to it, loaded inside the transaction. */
public record ImportacaoDetalhada(Importacao importacao, long contaId, String apelidoConta,
                                  List<MetricaFiltro> metricas) {
}
