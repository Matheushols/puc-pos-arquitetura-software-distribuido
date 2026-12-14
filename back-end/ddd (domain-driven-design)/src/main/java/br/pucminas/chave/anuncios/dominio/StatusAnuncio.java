package br.pucminas.chave.anuncios.dominio;

/** RN-A02: only DISPONIVEL shows in the search and takes proposals. */
public enum StatusAnuncio {
    DISPONIVEL,
    ALUGADO,
    /** The lease ended; the ad waits until the owner decides to list it again. */
    DESOCUPADO,
    RETIRADO
}
