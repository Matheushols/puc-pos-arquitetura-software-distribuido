package br.pucminas.garagem.interacoes.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A price drop (RN10) for one buyer who favorited the ad. */
public record AlertaDePreco(long id, UUID compradorId, UUID anuncioId, BigDecimal precoAnterior, BigDecimal precoNovo,
        Instant alteradoEm) {
}
