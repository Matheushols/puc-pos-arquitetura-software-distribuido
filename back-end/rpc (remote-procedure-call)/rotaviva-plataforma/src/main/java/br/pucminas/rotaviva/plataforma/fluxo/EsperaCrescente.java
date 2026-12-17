package br.pucminas.rotaviva.plataforma.fluxo;

import java.time.Duration;

/** Reconnection wait of long calls: 1 s, 2 s, 4 s... up to a ceiling (section 15.1). */
public final class EsperaCrescente {

    private final Duration inicial;
    private final Duration maxima;
    private Duration atual;

    public EsperaCrescente(Duration inicial, Duration maxima) {
        this.inicial = inicial;
        this.maxima = maxima;
        this.atual = inicial;
    }

    /** The wait before the next attempt; each call doubles the following one. */
    public synchronized Duration proxima() {
        Duration esta = atual;
        Duration dobro = atual.multipliedBy(2);
        atual = dobro.compareTo(maxima) > 0 ? maxima : dobro;
        return esta;
    }

    /** Called once a call is working again. */
    public synchronized void zerar() {
        atual = inicial;
    }
}
