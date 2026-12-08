package br.pucminas.volta.mensageria.consumo;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.JsonEventos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

/**
 * The idempotent consumer of section 10.2, fed by {@link CaixaDeEntrada}. Without Redis the database alone says
 * whether the event was already applied. Any exception goes back to the caller as an HTTP error: nobody retries.
 */
@Component
public class ReceptorDeEventos {

    private static final Logger LOG = LoggerFactory.getLogger(ReceptorDeEventos.class);

    private final EventosProcessados processados;
    private final TransactionTemplate transacao;

    public ReceptorDeEventos(EventosProcessados processados, TransactionTemplate transacao) {
        this.processados = processados;
        this.transacao = transacao;
    }

    public void receber(String texto, Rotas rotas) {
        Optional<Manipulador<Evento>> manipulador = rotas.para(JsonEventos.tipoDe(texto));
        if (manipulador.isEmpty()) {
            return;
        }
        Envelope<Evento> evento = JsonEventos.ler(texto);
        try (ContextoDeLog ignorado = contextoDeLog(evento)) {
            processar(evento, manipulador.get(), rotas.consumidor());
        }
    }

    private void processar(Envelope<Evento> evento, Manipulador<Evento> manipulador, String consumidor) {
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
