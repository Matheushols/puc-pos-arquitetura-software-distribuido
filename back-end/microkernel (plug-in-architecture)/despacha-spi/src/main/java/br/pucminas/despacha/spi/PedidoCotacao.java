package br.pucminas.despacha.spi;

import java.math.BigDecimal;

/** Immutable quote request handed to every plugin (RN11). */
public record PedidoCotacao(Local origem, Local destino, Pacote pacote, BigDecimal valorPedido) {
}
