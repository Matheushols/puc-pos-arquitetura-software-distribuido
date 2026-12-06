package br.pucminas.despacha.nucleo.plugins;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * RN10: after N failures or timeouts in a row the plugin is suspended for a while and not called.
 * When the time is up, exactly one call goes through as a test: success closes the breaker,
 * failure suspends the plugin again. Kept in memory and shared by every store (section 13.1).
 */
public class Disjuntor {

    private final int falhasParaAbrir;
    private final Duration tempoAberto;
    private final Clock relogio;

    private int falhasSeguidas;
    private Instant suspensoAte;
    private boolean chamadaDeTesteEmAndamento;

    public Disjuntor(int falhasParaAbrir, Duration tempoAberto, Clock relogio) {
        this.falhasParaAbrir = falhasParaAbrir;
        this.tempoAberto = tempoAberto;
        this.relogio = relogio;
    }

    public synchronized boolean permiteChamada() {
        if (suspensoAte == null) {
            return true;
        }
        if (relogio.instant().isBefore(suspensoAte) || chamadaDeTesteEmAndamento) {
            return false;
        }
        chamadaDeTesteEmAndamento = true;
        return true;
    }

    public synchronized void registrarSucesso() {
        falhasSeguidas = 0;
        suspensoAte = null;
        chamadaDeTesteEmAndamento = false;
    }

    public synchronized void registrarFalha() {
        falhasSeguidas++;
        if (chamadaDeTesteEmAndamento || falhasSeguidas >= falhasParaAbrir) {
            suspensoAte = relogio.instant().plus(tempoAberto);
            chamadaDeTesteEmAndamento = false;
        }
    }

    public synchronized EstadoDisjuntor estado() {
        return new EstadoDisjuntor(suspensoAte != null, falhasSeguidas, suspensoAte);
    }
}
