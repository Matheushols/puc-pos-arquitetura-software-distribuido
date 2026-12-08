package br.pucminas.pulso.aulas.negocio;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/** The current instant. Tests replace the clock. */
@Component
public class Relogio {

    private final Clock relogio;

    public Relogio(Clock relogio) {
        this.relogio = relogio;
    }

    public Instant agora() {
        return relogio.instant();
    }
}
