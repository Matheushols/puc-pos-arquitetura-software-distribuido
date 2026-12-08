package br.pucminas.pulso.matriculas.negocio;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/** Today's date in the chain's time zone. Tests replace the clock. */
@Component
public class Hoje {

    private final Clock relogio;

    public Hoje(Clock relogio) {
        this.relogio = relogio;
    }

    public LocalDate data() {
        return LocalDate.now(relogio);
    }
}
