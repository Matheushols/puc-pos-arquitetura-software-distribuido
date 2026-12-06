package br.pucminas.despacha.nucleo.cotacao;

import java.math.BigDecimal;

/** What the store's checkout asks: package, destination ZIP code and order value (RF06). */
public record SolicitacaoCotacao(String cepDestino, BigDecimal valorPedido, int comprimentoCm, int larguraCm,
                                 int alturaCm, BigDecimal pesoRealKg) {
}
