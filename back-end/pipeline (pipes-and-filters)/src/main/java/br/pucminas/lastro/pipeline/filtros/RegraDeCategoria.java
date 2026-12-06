package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.Sentido;

/**
 * A categorization rule as the categorizer receives it, detached from the database (RN12).
 *
 * @param texto searched inside the normalized history; already normalized
 */
public record RegraDeCategoria(String texto, Sentido sentido, String categoria, int prioridade,
                               boolean registrarSemTitulo) {
}
