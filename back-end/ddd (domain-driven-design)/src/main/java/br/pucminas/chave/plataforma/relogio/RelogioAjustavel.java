package br.pucminas.chave.plataforma.relogio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * The application clock, in Belo Horizonte time. It runs with the real clock from a given starting instant, so
 * the example of section 18 can happen in 2027 and 2028. Tests freeze it and move it by hand.
 */
public class RelogioAjustavel extends Clock {

    private final ZoneId fuso;
    private final Clock real = Clock.systemUTC();
    private volatile Duration deslocamento = Duration.ZERO;
    private volatile Instant parado;

    public RelogioAjustavel(ZoneId fuso) {
        this.fuso = fuso;
    }

    /** From now on the clock reads {@code instante} and keeps running. */
    public void ajustarPara(Instant instante) {
        parado = null;
        deslocamento = Duration.between(real.instant(), instante);
    }

    /** From now on the clock reads {@code instante} and stays there. */
    public void congelarEm(Instant instante) {
        parado = instante;
    }

    public void avancar(Duration duracao) {
        if (parado != null) {
            parado = parado.plus(duracao);
        } else {
            deslocamento = deslocamento.plus(duracao);
        }
    }

    @Override
    public Instant instant() {
        Instant fixo = parado;
        return fixo != null ? fixo : real.instant().plus(deslocamento);
    }

    @Override
    public ZoneId getZone() {
        return fuso;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return Clock.fixed(instant(), zona);
    }
}
