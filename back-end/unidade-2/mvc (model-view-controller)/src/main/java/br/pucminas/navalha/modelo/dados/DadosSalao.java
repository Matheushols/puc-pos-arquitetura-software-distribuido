package br.pucminas.navalha.modelo.dados;

/** RF01: the salon, the address of its public page and its time zone. */
public record DadosSalao(String nome, String slug, String fuso, int antecedenciaMinimaMin, int janelaDias) {
}
