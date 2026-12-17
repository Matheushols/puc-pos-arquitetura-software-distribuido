package br.pucminas.rotaviva.ingestao.regras;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import br.pucminas.rotaviva.telemetria.v1.Posicao;

/** Rejects positions a working GPS cannot produce (section 17). */
public final class ValidacaoDePosicao {

    private static final int LATITUDE_MAXIMA_E6 = 90_000_000;
    private static final int LONGITUDE_MAXIMA_E6 = 180_000_000;
    private static final int VELOCIDADE_MAXIMA_KMH = 250;
    private static final int GRAUS_NA_VOLTA = 360;

    private final Duration toleranciaNoFuturo;

    public ValidacaoDePosicao(Duration toleranciaNoFuturo) {
        this.toleranciaNoFuturo = toleranciaNoFuturo;
    }

    public Optional<Violacao> verificar(Posicao posicao, Instant agora) {
        if (posicao.getVeiculoId() == 0) {
            return violacao("veiculo_id", "obrigatorio");
        }
        if (posicao.getInstanteMs() <= 0) {
            return violacao("instante_ms", "obrigatorio");
        }
        if (Instant.ofEpochMilli(posicao.getInstanteMs()).isAfter(agora.plus(toleranciaNoFuturo))) {
            return violacao("instante_ms", "no futuro: relogio do rastreador adiantado");
        }
        if (Math.abs(posicao.getLatitudeE6()) > LATITUDE_MAXIMA_E6) {
            return violacao("latitude_e6", "fora de -90 a 90 graus");
        }
        if (Math.abs(posicao.getLongitudeE6()) > LONGITUDE_MAXIMA_E6) {
            return violacao("longitude_e6", "fora de -180 a 180 graus");
        }
        if (posicao.getVelocidadeKmh() > VELOCIDADE_MAXIMA_KMH) {
            return violacao("velocidade_kmh", "acima de " + VELOCIDADE_MAXIMA_KMH + " km/h");
        }
        if (posicao.getRumoGraus() >= GRAUS_NA_VOLTA) {
            return violacao("rumo_graus", "de 0 a 359 graus");
        }
        return Optional.empty();
    }

    private static Optional<Violacao> violacao(String campo, String motivo) {
        return Optional.of(new Violacao(campo, motivo));
    }
}
