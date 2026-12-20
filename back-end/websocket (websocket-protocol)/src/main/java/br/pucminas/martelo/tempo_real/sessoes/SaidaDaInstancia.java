package br.pucminas.martelo.tempo_real.sessoes;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import br.pucminas.martelo.tempo_real.PropriedadesTempoReal;
import br.pucminas.martelo.tempo_real.protocolo.Protocolo;

/**
 * Section 11.4: on SIGTERM the instance first tells HAProxy it is leaving, waits for it to notice, and only then
 * closes its connections with 1001, so the clients reconnect to the others.
 */
@Component
public class SaidaDaInstancia {

    private static final Logger LOG = LoggerFactory.getLogger(SaidaDaInstancia.class);
    private static final Duration DESPEDIDA = Duration.ofSeconds(5);

    private final RegistroSessoes registro;
    private final PropriedadesTempoReal propriedades;
    private final ApplicationContext contexto;
    private volatile boolean emAndamento;

    SaidaDaInstancia(RegistroSessoes registro, PropriedadesTempoReal propriedades, ApplicationContext contexto) {
        this.registro = registro;
        this.propriedades = propriedades;
        this.contexto = contexto;
    }

    public boolean emAndamento() {
        return emAndamento;
    }

    /** Before the other listeners: {@code Presenca} says goodbye when nobody is connected anymore. */
    @Order(Ordered.HIGHEST_PRECEDENCE)
    @EventListener
    void sair(ContextClosedEvent evento) {
        if (evento.getApplicationContext() != contexto) {
            return;
        }
        AvailabilityChangeEvent.publish(contexto, ReadinessState.REFUSING_TRAFFIC);
        int abertas = registro.todas().size();
        if (abertas > 0) {
            LOG.info("saindo: {} conexões vão para as outras instâncias", abertas);
            esperar(propriedades.saida());
        }
        emAndamento = true;
        registro.todas().forEach(sessao -> sessao.fechar(Protocolo.SERVIDOR_SAINDO));
        esperarDespedida();
    }

    private void esperarDespedida() {
        long limite = System.nanoTime() + DESPEDIDA.toNanos();
        while (!registro.todas().isEmpty() && System.nanoTime() < limite) {
            esperar(Duration.ofMillis(50));
        }
    }

    private static void esperar(Duration quanto) {
        try {
            Thread.sleep(quanto);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
