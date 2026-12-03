package br.pucminas.rango.business.regras;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * RN02: straight-line distance by the Haversine formula and the delivery radius check.
 * RN07: fee = base + max(0, distance - exempt distance) x price per km, rounded only at the end.
 */
public final class CalculadoraEntrega {

    private static final double RAIO_DA_TERRA_KM = 6371.0;

    private final BigDecimal distanciaIsentaKm;

    public CalculadoraEntrega(BigDecimal distanciaIsentaKm) {
        this.distanciaIsentaKm = distanciaIsentaKm;
    }

    public double distanciaKm(Coordenada origem, Coordenada destino) {
        double deltaLatitude = Math.toRadians(destino.latitude() - origem.latitude());
        double deltaLongitude = Math.toRadians(destino.longitude() - origem.longitude());
        double a = Math.pow(Math.sin(deltaLatitude / 2), 2)
                + Math.cos(Math.toRadians(origem.latitude()))
                * Math.cos(Math.toRadians(destino.latitude()))
                * Math.pow(Math.sin(deltaLongitude / 2), 2);
        return 2 * RAIO_DA_TERRA_KM * Math.asin(Math.sqrt(a));
    }

    public boolean atende(double distanciaKm, BigDecimal raioEntregaKm) {
        return BigDecimal.valueOf(distanciaKm).compareTo(raioEntregaKm) <= 0;
    }

    public BigDecimal taxa(double distanciaKm, BigDecimal taxaBase, BigDecimal valorPorKm) {
        BigDecimal excedente = BigDecimal.valueOf(distanciaKm).subtract(distanciaIsentaKm).max(BigDecimal.ZERO);
        return taxaBase.add(excedente.multiply(valorPorKm)).setScale(2, RoundingMode.HALF_UP);
    }

    /** Distance as shown to people and stored in the order: two decimal places. */
    public static BigDecimal arredondar(double distanciaKm) {
        return BigDecimal.valueOf(distanciaKm).setScale(2, RoundingMode.HALF_UP);
    }
}
