package br.pucminas.garagem.interacoes.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Favorito(UUID compradorId, UUID anuncioId, BigDecimal precoQuandoFavoritou, Instant criadoEm) {
}
