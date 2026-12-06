package br.pucminas.lastro.aplicacao.comando;

import br.pucminas.lastro.dominio.Sentido;

/** @param prioridade null puts the rule at the end of the list */
public record NovaRegra(String texto, Sentido sentido, String categoria, Integer prioridade,
                        boolean registrarSemTitulo) {
}
