package br.pucminas.garagem.anuncios.dominio;

import java.util.List;

/** Outcome of a command: the ad, the violations, or both (a draft is saved and still says why it is a draft). */
public record Resultado(Anuncio anuncio, List<Violacao> violacoes) {

    public static Resultado ok(Anuncio anuncio) {
        return new Resultado(anuncio, List.of());
    }

    public static Resultado recusado(Violacao... violacoes) {
        return new Resultado(null, List.of(violacoes));
    }

    public static Resultado recusado(List<Violacao> violacoes) {
        return new Resultado(null, violacoes);
    }
}
