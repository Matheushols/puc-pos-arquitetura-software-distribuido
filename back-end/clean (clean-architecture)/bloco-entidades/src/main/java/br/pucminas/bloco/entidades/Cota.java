package br.pucminas.bloco.entidades;

/** RN03: what one unit pays for one month, already rounded up to the cent. */
public record Cota(UnidadeId unidade, Dinheiro valor) {
}
