package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * How a bank lays out its CSV statement (RF01). Columns are 1-based, as a person reads them.
 *
 * @param linhasIgnoradas header lines skipped before the first entry
 */
@Embeddable
public record LayoutCsv(
        @Column(name = "csv_separador", length = 1) String separador,
        @Column(name = "csv_linhas_ignoradas") Integer linhasIgnoradas,
        @Column(name = "csv_coluna_data") Integer colunaData,
        @Column(name = "csv_coluna_historico") Integer colunaHistorico,
        @Column(name = "csv_coluna_valor") Integer colunaValor,
        @Column(name = "csv_formato_data", length = 20) String formatoData,
        @Column(name = "csv_codificacao", length = 20) String codificacao) {
}
