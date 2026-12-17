package br.pucminas.rotaviva.simulador;

import java.time.Duration;
import java.time.Instant;

import br.pucminas.rotaviva.telemetria.v1.Posicao;

/** A virtual truck driving the route back and forth at about 80 km/h, with its odometer. */
public final class Caminhao {

    /** How far a diverted truck drives from the route: past the 1000 m half width of the corridor. */
    static final double DESVIO_M = 2_400;

    private static final double VELOCIDADE_KMH = 80;

    private final int veiculoId;
    private final Rota rota;
    private double posicaoNaRotaM;
    private boolean ida;
    private double odometroM;

    public Caminhao(int veiculoId, Rota rota, double inicioM, boolean ida) {
        this.veiculoId = veiculoId;
        this.rota = rota;
        this.posicaoNaRotaM = inicioM;
        this.ida = ida;
        this.odometroM = 100_000 + veiculoId * 1_000.0;
    }

    public int veiculoId() {
        return veiculoId;
    }

    /** Drives for {@code intervalo} and reports where the truck is now. */
    public Posicao andar(Duration intervalo, Instant agora, boolean desviado) {
        double metros = VELOCIDADE_KMH / 3.6 * intervalo.toMillis() / 1_000.0;
        posicaoNaRotaM += ida ? metros : -metros;
        if (ida ? posicaoNaRotaM >= rota.comprimentoM() : posicaoNaRotaM <= 0) {
            ida = !ida;
            posicaoNaRotaM = Math.clamp(posicaoNaRotaM, 0, rota.comprimentoM());
        }
        odometroM += metros;
        Rota.Ponto ponto = rota.em(posicaoNaRotaM, ida);
        if (desviado) {
            ponto = ponto.aoLado(DESVIO_M);
        }
        return Posicao.newBuilder()
                .setVeiculoId(veiculoId)
                .setInstanteMs(agora.toEpochMilli())
                .setLatitudeE6((int) Math.round(ponto.latitude() * 1e6))
                .setLongitudeE6((int) Math.round(ponto.longitude() * 1e6))
                .setVelocidadeKmh((int) VELOCIDADE_KMH)
                .setRumoGraus((int) Math.round(ponto.rumoGraus()) % 360)
                .setIgnicao(true)
                .setOdometroM((int) odometroM)
                .build();
    }
}
