package br.pucminas.rango.business.regras;

import java.math.BigDecimal;

public record Coordenada(double latitude, double longitude) {

    public static Coordenada de(BigDecimal latitude, BigDecimal longitude) {
        return new Coordenada(latitude.doubleValue(), longitude.doubleValue());
    }
}
