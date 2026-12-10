package br.pucminas.plateia.gravador;

import br.pucminas.plateia.modelo.Mudanca;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Objects;

/**
 * Consumes the pump in batches of up to 500 changes or every second (section 9.5). One transaction per batch, one
 * savepoint per change: a change the database refuses (the unique ticket per seat) does not block the others.
 * The offsets are committed after the transaction, so a crash only makes Kafka deliver the batch again.
 */
@Component
public class ConsumidorMudancas {

    private static final Logger LOG = LoggerFactory.getLogger(ConsumidorMudancas.class);

    private final AplicadorPorVersao aplicador;
    private final TransactionTemplate lote;
    private final TransactionTemplate mudanca;

    public ConsumidorMudancas(AplicadorPorVersao aplicador, PlatformTransactionManager transacoes) {
        this.aplicador = aplicador;
        this.lote = new TransactionTemplate(transacoes);
        this.mudanca = new TransactionTemplate(transacoes);
        this.mudanca.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
    }

    @KafkaListener(topics = Mudanca.TOPICO, groupId = "${spring.kafka.consumer.group-id}", batch = "true")
    public void consumir(List<String> mensagens) {
        List<Mudanca> mudancas = mensagens.stream().map(ConsumidorMudancas::ler).filter(Objects::nonNull).toList();
        lote.executeWithoutResult(status -> mudancas.forEach(this::aplicar));
    }

    private void aplicar(Mudanca alteracao) {
        try {
            mudanca.executeWithoutResult(status -> aplicador.aplicar(alteracao));
        } catch (DataIntegrityViolationException e) {
            LOG.error("Mudança {} de {} {} recusada pelo banco: {}", alteracao.mudancaId(), alteracao.entidade(),
                    alteracao.id(), e.getMostSpecificCause().getMessage());
        }
    }

    private static Mudanca ler(String mensagem) {
        try {
            return Mudanca.deJson(mensagem);
        } catch (IllegalArgumentException e) {
            LOG.error("Mensagem ilegível na bomba, ignorada: {}", mensagem);
            return null;
        }
    }
}
