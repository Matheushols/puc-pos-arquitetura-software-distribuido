package br.pucminas.despacha.spi;

import java.math.BigDecimal;

/** The package with the chargeable weight the core already computed (RN03). */
public record Pacote(int comprimentoCm, int larguraCm, int alturaCm, BigDecimal pesoRealKg, BigDecimal pesoTaxadoKg) {

    public int somaDimensoes() {
        return comprimentoCm + larguraCm + alturaCm;
    }

    public int maiorLado() {
        return Math.max(comprimentoCm, Math.max(larguraCm, alturaCm));
    }
}
