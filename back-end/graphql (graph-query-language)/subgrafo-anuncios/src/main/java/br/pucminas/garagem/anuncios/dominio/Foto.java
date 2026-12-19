package br.pucminas.garagem.anuncios.dominio;

import java.util.UUID;

/** The first photo ({@code ordem = 1}) is the cover. */
public record Foto(UUID anuncioId, int ordem, String url) {

    public static final int ORDEM_DA_CAPA = 1;
}
