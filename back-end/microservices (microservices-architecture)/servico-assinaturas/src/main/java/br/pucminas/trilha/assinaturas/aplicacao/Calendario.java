package br.pucminas.trilha.assinaturas.aplicacao;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Due dates and the 7 days of RN05 are counted in Brazilian calendar days, whatever the server's zone. */
@Component
public class Calendario {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final Clock relogio;

    public Calendario(Clock relogio) {
        this.relogio = relogio;
    }

    public Instant agora() {
        return relogio.instant();
    }

    public LocalDate hoje() {
        return LocalDate.ofInstant(relogio.instant(), FUSO);
    }
}
