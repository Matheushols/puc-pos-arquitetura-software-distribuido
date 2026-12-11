package br.pucminas.aval.api.simulador;

import java.util.List;

public record Simulacao(Oferta oferta, List<Parcela> cronograma) {
}
