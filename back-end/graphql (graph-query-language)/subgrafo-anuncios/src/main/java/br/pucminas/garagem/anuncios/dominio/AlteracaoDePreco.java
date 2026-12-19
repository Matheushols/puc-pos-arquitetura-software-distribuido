package br.pucminas.garagem.anuncios.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AlteracaoDePreco(UUID anuncioId, BigDecimal precoAnterior, BigDecimal precoNovo, Instant alteradoEm) {
}
