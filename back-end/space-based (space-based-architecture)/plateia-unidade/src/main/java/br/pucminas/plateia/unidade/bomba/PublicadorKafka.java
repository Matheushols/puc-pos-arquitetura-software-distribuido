package br.pucminas.plateia.unidade.bomba;

import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.unidade.erro.Erros;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

/**
 * Sends changes keyed by entity id, so the changes of one seat or reservation keep their order in Kafka. Asynchronous
 * changes go through a bounded queue drained by one thread: a request never blocks on Kafka, and a failed send goes
 * back to the head of the queue to be sent again.
 */
public class PublicadorKafka implements PublicadorMudancas {

    private static final Logger LOG = LoggerFactory.getLogger(PublicadorKafka.class);
    private static final Duration ESPERA_SINCRONA = Duration.ofSeconds(10);
    private static final Duration PAUSA_APOS_FALHA = Duration.ofSeconds(1);

    private final KafkaTemplate<String, String> kafka;
    private final LinkedBlockingDeque<Mudanca> pendentes;
    private final int limite;
    private final Thread enviador;
    private volatile boolean falhando;

    public PublicadorKafka(KafkaTemplate<String, String> kafka, int limitePendentes) {
        this.kafka = kafka;
        this.limite = limitePendentes;
        this.pendentes = new LinkedBlockingDeque<>();
        this.enviador = Thread.ofVirtual().name("bomba-de-dados").start(this::esvaziar);
    }

    @Override
    public void publicar(List<Mudanca> mudancas) {
        pendentes.addAll(mudancas);
    }

    @Override
    public void publicarAgora(List<Mudanca> mudancas) {
        List<CompletableFuture<?>> envios = mudancas.stream()
                .<CompletableFuture<?>>map(this::enviar)
                .toList();
        try {
            CompletableFuture.allOf(envios.toArray(CompletableFuture[]::new))
                    .get(ESPERA_SINCRONA.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw Erros.bombaIndisponivel();
        } catch (Exception e) {
            LOG.warn("Kafka não confirmou {} mudanças síncronas: {}", mudancas.size(), e.getMessage());
            throw Erros.bombaIndisponivel();
        }
    }

    @Override
    public boolean aceitaNovas() {
        return pendentes.size() < limite;
    }

    public int pendentes() {
        return pendentes.size();
    }

    private void esvaziar() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Mudanca mudanca = pendentes.takeFirst();
                if (falhando) {
                    Thread.sleep(PAUSA_APOS_FALHA);
                }
                enviar(mudanca).whenComplete((ok, erro) -> {
                    falhando = erro != null;
                    if (erro != null) {
                        pendentes.offerFirst(mudanca);
                    }
                });
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException e) {
                LOG.warn("Falha ao entregar mudança ao Kafka: {}", e.getMessage());
            }
        }
    }

    private CompletableFuture<?> enviar(Mudanca mudanca) {
        try {
            return kafka.send(Mudanca.TOPICO, mudanca.id(), mudanca.paraJson());
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @PreDestroy
    public void parar() {
        enviador.interrupt();
        kafka.flush();
    }
}
