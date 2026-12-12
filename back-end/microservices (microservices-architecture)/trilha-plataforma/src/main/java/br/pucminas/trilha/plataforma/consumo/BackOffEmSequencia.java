package br.pucminas.trilha.plataforma.consumo;

import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;

import java.time.Duration;
import java.util.Iterator;
import java.util.List;

/** Waits a given list of intervals between retries (1, 5 and 30 seconds by default), then gives up. */
public class BackOffEmSequencia implements BackOff {

    private final List<Duration> esperas;

    public BackOffEmSequencia(List<Duration> esperas) {
        this.esperas = List.copyOf(esperas);
    }

    @Override
    public BackOffExecution start() {
        Iterator<Duration> proximas = esperas.iterator();
        return () -> proximas.hasNext() ? proximas.next().toMillis() : BackOffExecution.STOP;
    }
}
