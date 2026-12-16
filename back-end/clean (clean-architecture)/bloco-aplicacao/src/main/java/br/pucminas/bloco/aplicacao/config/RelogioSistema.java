package br.pucminas.bloco.aplicacao.config;

import br.pucminas.bloco.casosdeuso.portas.Relogio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * The system clock behind the {@link Relogio} port. For demonstrations it can start at another instant and run
 * from there ({@code BLOCO_RELOGIO_INICIO}), so the example of section 15 happens in January 2027.
 */
public class RelogioSistema implements Relogio {

    private final Clock relogio;

    public RelogioSistema(ZoneId fuso, Instant inicio) {
        Clock sistema = Clock.system(fuso);
        this.relogio = inicio == null ? sistema : Clock.offset(sistema, Duration.between(sistema.instant(), inicio));
    }

    @Override
    public Instant agora() {
        return relogio.instant();
    }

    @Override
    public ZoneId fuso() {
        return relogio.getZone();
    }
}
