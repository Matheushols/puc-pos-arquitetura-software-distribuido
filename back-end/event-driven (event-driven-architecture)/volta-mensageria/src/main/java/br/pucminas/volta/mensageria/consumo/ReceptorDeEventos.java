package br.pucminas.volta.mensageria.consumo;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.JsonEventos;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

/**
 * The idempotent consumer of section 10.2. Each {@code @KafkaListener} of a service hands its records here with
 * its routes. Any exception goes back to Kafka's error handler, which retries or sends the event to the DLQ.
 */
@Component
public class ReceptorDeEventos {

    private static final Logger LOG = LoggerFactory.getLogger(ReceptorDeEventos.class);

    private final FiltroDeRepetidos filtro;
    private final EventosProcessados processados;
    private final TransactionTemplate transacao;

    public ReceptorDeEventos(FiltroDeRepetidos filtro, EventosProcessados processados, TransactionTemplate transacao) {
        this.filtro = filtro;
        this.processados = processados;
        this.transacao = transacao;
    }

    public void receber(ConsumerRecord<String, String> registro, Rotas rotas) {
        Optional<Manipulador<Evento>> manipulador = rotas.para(JsonEventos.tipoDe(registro.value()));
        if (manipulador.isEmpty()) {
            return;
        }
        Envelope<Evento> evento = JsonEventos.ler(registro.value());
        try (ContextoDeLog ignorado = contextoDeLog(evento)) {
            processar(evento, manipulador.get(), rotas.consumidor());
        }
    }

    private void processar(Envelope<Evento> evento, Manipulador<Evento> manipulador, String consumidor) {
        if (filtro.jaProcessado(consumidor, evento.eventoId())) {
            LOG.debug("{} repetido, descartado pelo Redis.", evento.tipo());
            return;
        }
        Boolean aplicado = transacao.execute(status -> {
            if (!processados.registrar(consumidor, evento.eventoId())) {
                return false;
            }
            manipulador.aplicar(evento);
            return true;
        });
        if (!Boolean.TRUE.equals(aplicado)) {
            LOG.debug("{} repetido, descartado pelo banco.", evento.tipo());
        }
        filtro.marcar(consumidor, evento.eventoId());
    }

    /** correlacaoId in every log line written while the event is processed (section 18). */
    private static ContextoDeLog contextoDeLog(Envelope<Evento> evento) {
        MDC.put("correlacaoId", evento.correlacaoId().toString());
        MDC.put("eventoId", evento.eventoId().toString());
        MDC.put("tipo", evento.tipo());
        return ContextoDeLog.INSTANCIA;
    }

    private enum ContextoDeLog implements AutoCloseable {
        INSTANCIA;

        @Override
        public void close() {
            MDC.remove("correlacaoId");
            MDC.remove("eventoId");
            MDC.remove("tipo");
        }
    }
}
