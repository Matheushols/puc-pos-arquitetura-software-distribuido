package br.pucminas.trilha.plataforma.consumo;

import br.pucminas.trilha.plataforma.eventos.Envelope;
import br.pucminas.trilha.plataforma.eventos.JsonEventos;
import br.pucminas.trilha.plataforma.rastreamento.Correlacao;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.Optional;

/**
 * The idempotent consumer of section 9.3. Each {@code @KafkaListener} hands its records here with its routes.
 * Any exception goes back to the Kafka error handler, which retries or sends the event to {@code <topic>.dlq}.
 */
public class ReceptorDeEventos {

    private static final Logger LOG = LoggerFactory.getLogger(ReceptorDeEventos.class);

    private final RegistroDeProcessados registro;

    public ReceptorDeEventos(RegistroDeProcessados registro) {
        this.registro = registro;
    }

    public void receber(ConsumerRecord<String, String> mensagem, Rotas rotas) {
        Optional<Rotas.Rota<?>> rota = rotas.para(JsonEventos.tipoDe(mensagem.value()));
        if (rota.isEmpty()) {
            return;
        }
        Envelope envelope = JsonEventos.ler(mensagem.value());
        MDC.put("correlacaoId", envelope.correlacaoId().toString());
        MDC.put("eventoId", envelope.eventoId().toString());
        Correlacao.definir(envelope.correlacaoId());
        try {
            boolean aplicado = registro.executarUmaVez(rotas.consumidor(), envelope.eventoId(),
                    () -> rota.get().aplicar(envelope));
            if (!aplicado) {
                LOG.debug("{} {} repetido, descartado.", envelope.tipo(), envelope.eventoId());
            }
        } finally {
            Correlacao.limpar();
            MDC.remove("correlacaoId");
            MDC.remove("eventoId");
        }
    }
}
