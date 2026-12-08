package br.pucminas.volta.antifraude.persistencia;

import java.math.BigDecimal;

/** How many purchases of the user were evaluated, and their total. */
public record ResumoDoUsuario(long quantidade, BigDecimal soma) {
}
