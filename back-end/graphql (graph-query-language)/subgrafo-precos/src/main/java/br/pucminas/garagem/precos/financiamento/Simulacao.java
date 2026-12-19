package br.pucminas.garagem.precos.financiamento;

import java.math.BigDecimal;

/** @param taxaMensal in % a month */
public record Simulacao(BigDecimal entrada, BigDecimal valorFinanciado, int parcelas, BigDecimal taxaMensal,
        BigDecimal valorParcela, BigDecimal totalPago, BigDecimal juros) {
}
