package br.pucminas.pulso.financeiro.dominio;

import java.math.BigDecimal;

/** What a payment is made of (RN18). */
public record Encargos(BigDecimal principal, BigDecimal multa, BigDecimal juros, long diasDeAtraso) {

    public BigDecimal total() {
        return principal.add(multa).add(juros);
    }
}
