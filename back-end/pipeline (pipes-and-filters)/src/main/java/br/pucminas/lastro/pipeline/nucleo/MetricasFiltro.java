package br.pucminas.lastro.pipeline.nucleo;

import java.util.concurrent.TimeUnit;

/**
 * Counters of one stage. Each stage runs on a single thread, and the executor only reads the
 * counters after joining that thread, so plain fields are enough.
 */
public final class MetricasFiltro {

    private final int ordem;
    private final String filtro;
    private int entradas;
    private int saidas;
    private int descartes;
    private long duracaoNanos;

    MetricasFiltro(int ordem, String filtro) {
        this.ordem = ordem;
        this.filtro = filtro;
    }

    void contarEntrada() {
        entradas++;
    }

    void contarSaida() {
        saidas++;
    }

    void contarDescarte() {
        descartes++;
    }

    void somarDuracao(long nanos) {
        duracaoNanos += nanos;
    }

    public int ordem() {
        return ordem;
    }

    public String filtro() {
        return filtro;
    }

    public int entradas() {
        return entradas;
    }

    public int saidas() {
        return saidas;
    }

    public int descartes() {
        return descartes;
    }

    public long duracaoMs() {
        return TimeUnit.NANOSECONDS.toMillis(duracaoNanos);
    }
}
