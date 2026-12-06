package br.pucminas.lastro.pipeline.filtros;

import java.nio.charset.Charset;

/**
 * How to read a CSV statement, as the CSV reader receives it (detached from the JPA entity).
 * Columns are 1-based.
 */
public record LayoutDoArquivo(char separador, int linhasIgnoradas, int colunaData, int colunaHistorico,
                              int colunaValor, String formatoData, Charset codificacao) {
}
