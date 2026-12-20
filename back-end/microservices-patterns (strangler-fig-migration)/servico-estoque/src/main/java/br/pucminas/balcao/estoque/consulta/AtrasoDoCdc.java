package br.pucminas.balcao.estoque.consulta;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Section 19: how old the last news from the monolith is. The instant is shared in Redis because only one instance
 * consumes each partition; without Redis, each instance trusts what it has seen.
 */
@Component
public class AtrasoDoCdc {

    private static final Logger LOG = LoggerFactory.getLogger(AtrasoDoCdc.class);
    private static final String CHAVE = "cdc:visto";

    private final StringRedisTemplate redis;
    private final Clock relogio;
    private final Duration maximo;
    private final Timer porEvento;
    private volatile Instant visto;

    AtrasoDoCdc(StringRedisTemplate redis, Clock relogio, MeterRegistry metricas,
                @Value("${balcao.atraso-maximo-do-cdc}") Duration maximo) {
        this.redis = redis;
        this.relogio = relogio;
        this.maximo = maximo;
        this.visto = relogio.instant();
        this.porEvento = Timer.builder("balcao.cdc.atraso").publishPercentiles(0.95).register(metricas);
        Gauge.builder("balcao.cdc.silencio.segundos", this, a -> a.silencio().toSeconds()).register(metricas);
    }

    public void recebido(Instant gravadoNoLegado) {
        porEvento.record(Duration.between(gravadoNoLegado, relogio.instant()));
        batimento(gravadoNoLegado);
    }

    public void batimento(Instant instante) {
        visto = instante;
        try {
            redis.opsForValue().set(CHAVE, Long.toString(instante.toEpochMilli()));
        } catch (DataAccessException erro) {
            LOG.debug("Redis fora: o instante do CDC fica só nesta instância.");
        }
    }

    public boolean excedido() {
        return silencio().compareTo(maximo) > 0;
    }

    @Scheduled(fixedDelay = 10_000, initialDelay = 60_000)
    void alertar() {
        if (excedido()) {
            LOG.error("ALERTA: CDC parado há {} s. A disponibilidade passa a mostrar \"consulte a loja\".",
                    silencio().toSeconds());
        }
    }

    private Duration silencio() {
        Instant ultimo = visto;
        try {
            String compartilhado = redis.opsForValue().get(CHAVE);
            if (compartilhado != null) {
                Instant deOutra = Instant.ofEpochMilli(Long.parseLong(compartilhado));
                ultimo = deOutra.isAfter(ultimo) ? deOutra : ultimo;
            }
        } catch (DataAccessException erro) {
            LOG.debug("Redis fora: usando o instante desta instância.");
        }
        return Duration.between(ultimo, relogio.instant());
    }
}
