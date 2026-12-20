package br.pucminas.balcao.pedidos.aplicacao;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/** Nobody commands a choreographed saga, so somebody has to notice when it stops (section 11.5). */
@Component
class Rotinas {

    private static final Logger LOG = LoggerFactory.getLogger(Rotinas.class);

    private final RepositorioDePedidos pedidos;
    private final Clock relogio;
    private final Duration limite;
    private volatile int parados;

    Rotinas(RepositorioDePedidos pedidos, Clock relogio, MeterRegistry metricas,
            @Value("${balcao.parado-depois-de}") Duration limite) {
        this.pedidos = pedidos;
        this.relogio = relogio;
        this.limite = limite;
        Gauge.builder("balcao.pedidos.parados", this, rotinas -> rotinas.parados).register(metricas);
    }

    @Scheduled(fixedDelay = 30_000)
    void procurarParados() {
        parados = pedidos.paradosDesde(relogio.instant().minus(limite));
        if (parados > 0) {
            LOG.error("ALERTA: {} pedidos em CRIADO há mais de {} s. O rastreamento mostra onde a saga parou.",
                    parados, limite.toSeconds());
        }
    }

    @Scheduled(cron = "0 0 4 * * *")
    void anonimizar() {
        LOG.info("{} pedidos com mais de 5 anos anonimizados.", pedidos.anonimizarAntigos());
    }
}
