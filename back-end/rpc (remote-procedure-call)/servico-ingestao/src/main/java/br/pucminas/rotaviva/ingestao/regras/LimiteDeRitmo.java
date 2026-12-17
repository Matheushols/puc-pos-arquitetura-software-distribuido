package br.pucminas.rotaviva.ingestao.regras;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token bucket per vehicle (section 18, excessive consumption). The bucket holds the 2,000 positions a
 * tracker may resend at once after losing signal (RN03) and refills at the sustained rate, so a tracker
 * stuck in a loop is cut off while a legitimate batch goes through.
 */
public final class LimiteDeRitmo {

    private final double porSegundo;
    private final double capacidade;
    private final Clock relogio;
    private final Map<Integer, Balde> baldes = new ConcurrentHashMap<>();

    public LimiteDeRitmo(int porSegundo, int capacidade, Clock relogio) {
        this.porSegundo = porSegundo;
        this.capacidade = capacidade;
        this.relogio = relogio;
    }

    /** @return false when the vehicle is above its rate */
    public boolean consumir(int veiculoId) {
        long agoraMs = relogio.millis();
        return baldes.computeIfAbsent(veiculoId, id -> new Balde(capacidade, agoraMs)).consumir(agoraMs);
    }

    private final class Balde {
        private double fichas;
        private long ultimoMs;

        private Balde(double fichas, long ultimoMs) {
            this.fichas = fichas;
            this.ultimoMs = ultimoMs;
        }

        private synchronized boolean consumir(long agoraMs) {
            long decorridoMs = Math.max(0, agoraMs - ultimoMs);
            fichas = Math.min(capacidade, fichas + decorridoMs * porSegundo / 1000.0);
            ultimoMs = agoraMs;
            if (fichas < 1) {
                return false;
            }
            fichas -= 1;
            return true;
        }
    }
}
