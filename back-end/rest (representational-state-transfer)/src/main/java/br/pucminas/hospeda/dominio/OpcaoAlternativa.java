package br.pucminas.hospeda.dominio;

/** Another room type still free for the whole stay, suggested when the requested one is sold out. */
public record OpcaoAlternativa(String tipo, String nome, int livres) {
}
