package br.pucminas.plantao.modelo.relogio;

import br.pucminas.plantao.modelo.eventos.Inscricao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The application clock. It may start at a given instant (to replay the night of section 16 on any date) and run
 * faster than real time (the {@code demo} profile runs 20 times faster). Ticks come at the configured interval of
 * clock time, which with acceleration means more often in real time.
 */
public class RelogioSistema implements Relogio, AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(RelogioSistema.class);

    private final Clock real;
    private final ZoneId fuso;
    private final Instant inicioReal;
    private final Instant inicioSimulado;
    private final int aceleracao;
    private final List<Consumer<Instant>> ouvintes = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService tiques;

    public RelogioSistema(Clock real, ZoneId fuso, Instant inicio, int aceleracao, Duration intervaloDoTique) {
        this.real = real;
        this.fuso = fuso;
        this.inicioReal = real.instant();
        this.inicioSimulado = inicio == null ? inicioReal : inicio;
        this.aceleracao = Math.max(1, aceleracao);
        this.tiques = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("relogio-tique").daemon()
                .factory());
        long periodoMs = Math.max(50, intervaloDoTique.toMillis() / this.aceleracao);
        tiques.scheduleAtFixedRate(this::tique, periodoMs, periodoMs, TimeUnit.MILLISECONDS);
    }

    @Override
    public Instant agora() {
        Duration decorrido = Duration.between(inicioReal, real.instant());
        return inicioSimulado.plus(decorrido.multipliedBy(aceleracao));
    }

    @Override
    public ZoneId fuso() {
        return fuso;
    }

    @Override
    public Inscricao aCadaTique(Consumer<Instant> ouvinte) {
        ouvintes.add(ouvinte);
        return () -> ouvintes.remove(ouvinte);
    }

    @Override
    public void close() {
        tiques.shutdownNow();
    }

    private void tique() {
        Instant agora = agora();
        for (Consumer<Instant> ouvinte : ouvintes) {
            try {
                ouvinte.accept(agora);
            } catch (RuntimeException e) {
                LOG.warn("Um ouvinte do relógio falhou", e);
            }
        }
    }
}
