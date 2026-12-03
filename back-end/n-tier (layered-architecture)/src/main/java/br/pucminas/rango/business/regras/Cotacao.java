package br.pucminas.rango.business.regras;

import java.math.BigDecimal;

/** RN09: total = subtotal + delivery fee - discount, never below zero. */
public record Cotacao(BigDecimal subtotal, BigDecimal taxaEntrega, BigDecimal desconto, BigDecimal total) {

    public static Cotacao calcular(BigDecimal subtotal, BigDecimal taxaEntrega, BigDecimal desconto) {
        BigDecimal total = subtotal.add(taxaEntrega).subtract(desconto).max(BigDecimal.ZERO);
        return new Cotacao(subtotal, taxaEntrega, desconto, total);
    }

    /** Change owed for a cash payment, or null when no "change for" amount was given. */
    public BigDecimal trocoPara(BigDecimal valorEntregue) {
        return valorEntregue == null ? null : valorEntregue.subtract(total);
    }
}
