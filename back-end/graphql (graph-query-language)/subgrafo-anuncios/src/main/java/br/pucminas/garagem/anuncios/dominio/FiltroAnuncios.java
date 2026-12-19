package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;

/** Every criterion is optional. */
public record FiltroAnuncios(
        String marca,
        String modelo,
        BigDecimal precoMaximo,
        Integer anoMinimo,
        Integer quilometragemMaxima,
        String cidade,
        Cambio cambio) {

    public static final FiltroAnuncios VAZIO = new FiltroAnuncios(null, null, null, null, null, null, null);
}
