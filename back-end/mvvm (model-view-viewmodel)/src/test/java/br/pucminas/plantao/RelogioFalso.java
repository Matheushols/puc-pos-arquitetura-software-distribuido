package br.pucminas.plantao;

import br.pucminas.plantao.modelo.eventos.Inscricao;
import br.pucminas.plantao.modelo.relogio.Relogio;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Section 19.3: a clock the tests move by hand, and whose ticks they fire. */
public class RelogioFalso implements Relogio {

    public static final ZoneId BELO_HORIZONTE = ZoneId.of("America/Sao_Paulo");

    private volatile Instant agora;
    private final List<Consumer<Instant>> ouvintes = new CopyOnWriteArrayList<>();

    public RelogioFalso(Instant inicio) {
        this.agora = inicio;
    }

    /** "2026-12-18T20:15" in Belo Horizonte. */
    public static Instant em(String dataHoraLocal) {
        return OffsetDateTime.parse(dataHoraLocal + ":00-03:00").toInstant();
    }

    public void ajustar(Instant instante) {
        this.agora = instante;
    }

    public void ajustar(String dataHoraLocal) {
        ajustar(em(dataHoraLocal));
    }

    public void avancar(Duration duracao) {
        this.agora = agora.plus(duracao);
    }

    /** Moves the clock and fires one tick, as the real clock does every 15 seconds. */
    public void tique(Duration duracao) {
        avancar(duracao);
        tique();
    }

    public void tique() {
        ouvintes.forEach(ouvinte -> ouvinte.accept(agora));
    }

    public int quantidadeDeOuvintes() {
        return ouvintes.size();
    }

    @Override
    public Instant agora() {
        return agora;
    }

    @Override
    public ZoneId fuso() {
        return BELO_HORIZONTE;
    }

    @Override
    public Inscricao aCadaTique(Consumer<Instant> ouvinte) {
        ouvintes.add(ouvinte);
        return () -> ouvintes.remove(ouvinte);
    }
}
