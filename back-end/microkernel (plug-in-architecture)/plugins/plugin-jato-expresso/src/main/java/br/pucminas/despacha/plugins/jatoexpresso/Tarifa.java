package br.pucminas.despacha.plugins.jatoexpresso;

import br.pucminas.despacha.spi.LeitorConfiguracao;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Jato Expresso's numbers, all from the store's configuration (section 19). */
record Tarifa(BigDecimal taxaBase, BigDecimal valorPorKm, BigDecimal valorPorKg, BigDecimal fatorRodoviario,
              BigDecimal pesoMaximoKg, BigDecimal kmPorDiaUtil) {

    static final String TAXA_BASE = "taxaBase";
    static final String VALOR_POR_KM = "valorPorKm";
    static final String VALOR_POR_KG = "valorPorKg";
    static final String FATOR_RODOVIARIO = "fatorRodoviario";
    static final String PESO_MAXIMO_KG = "pesoMaximoKg";
    static final String KM_POR_DIA_UTIL = "kmPorDiaUtil";

    static Tarifa ler(LeitorConfiguracao leitor) {
        return new Tarifa(leitor.decimalPositivo(TAXA_BASE), leitor.decimalPositivo(VALOR_POR_KM),
                leitor.decimalPositivo(VALOR_POR_KG), leitor.decimalPositivo(FATOR_RODOVIARIO),
                leitor.decimalPositivo(PESO_MAXIMO_KG), leitor.decimalPositivo(KM_POR_DIA_UTIL));
    }

    BigDecimal preco(BigDecimal distanciaKm, BigDecimal pesoTaxadoKg) {
        return taxaBase.add(distanciaKm.multiply(valorPorKm)).add(pesoTaxadoKg.multiply(valorPorKg))
                .setScale(2, RoundingMode.HALF_UP);
    }

    int prazoDiasUteis(BigDecimal distanciaKm) {
        int dias = distanciaKm.divide(kmPorDiaUtil, 0, RoundingMode.CEILING).intValueExact();
        return Math.max(1, dias);
    }
}
