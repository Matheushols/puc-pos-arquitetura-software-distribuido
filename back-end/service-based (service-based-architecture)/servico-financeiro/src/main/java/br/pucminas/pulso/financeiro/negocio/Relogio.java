package br.pucminas.pulso.financeiro.negocio;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

/** Current date and instant in the chain's time zone. Tests replace the clock. */
@Component
public class Relogio {

    private final Clock relogio;

    public Relogio(Clock relogio) {
        this.relogio = relogio;
    }

    public LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    public Instant agora() {
        return relogio.instant();
    }
}
