package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;
import java.time.Instant;

/** Events for the other subgraphs, recorded in the same transaction as the change. */
public interface Eventos {

    void publicado(Anuncio anuncio, Instant quando);

    void precoAlterado(Anuncio anuncio, BigDecimal precoAnterior, Instant quando);

    void statusAlterado(Anuncio anuncio, Instant quando);
}
