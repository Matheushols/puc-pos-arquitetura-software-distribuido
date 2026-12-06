package br.pucminas.despacha.plugins.jatoexpresso;

import br.pucminas.despacha.spi.Local;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Straight-line distance between two cities by the Haversine formula, Earth radius 6,371 km. */
final class CalculadoraDistancia {

    private static final double RAIO_DA_TERRA_KM = 6371.0;

    BigDecimal linhaRetaKm(Local origem, Local destino) {
        double lat1 = Math.toRadians(origem.latitude().doubleValue());
        double lat2 = Math.toRadians(destino.latitude().doubleValue());
        double deltaLat = lat2 - lat1;
        double deltaLon = Math.toRadians(destino.longitude().doubleValue() - origem.longitude().doubleValue());

        double a = Math.pow(Math.sin(deltaLat / 2), 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(deltaLon / 2), 2);
        double distancia = 2 * RAIO_DA_TERRA_KM * Math.asin(Math.sqrt(a));
        return BigDecimal.valueOf(distancia).setScale(2, RoundingMode.HALF_UP);
    }

    /** Road distance estimate: the straight line times the road factor. */
    BigDecimal estradaKm(Local origem, Local destino, BigDecimal fatorRodoviario) {
        return linhaRetaKm(origem, destino).multiply(fatorRodoviario).setScale(2, RoundingMode.HALF_UP);
    }
}
