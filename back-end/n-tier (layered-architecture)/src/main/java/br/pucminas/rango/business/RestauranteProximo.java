package br.pucminas.rango.business;

import br.pucminas.rango.model.Restaurante;

import java.math.BigDecimal;

/** A restaurant as seen from one delivery address. */
public record RestauranteProximo(Restaurante restaurante, double distanciaKm, BigDecimal taxaEntrega, boolean aberto) {
}
