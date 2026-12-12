package br.pucminas.trilha.aprendizado.aplicacao;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Days of RN09 and of MinutosAssistidosDoDia are Brazilian calendar days. */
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
