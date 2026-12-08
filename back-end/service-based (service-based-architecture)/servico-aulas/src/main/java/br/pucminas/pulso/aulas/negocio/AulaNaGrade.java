package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Aula;

/** RF06: a class with the free spots and the size of its waiting list. */
public record AulaNaGrade(Aula aula, int vagas, int fila) {
}
