package br.pucminas.volta.mensageria.outbox;

import br.pucminas.volta.mensageria.MensageriaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Section 10.1: reads the outbox every 200 ms and publishes in creation order. If it stops between publishing and
 * marking, the event goes out again on the next round, which the idempotent consumers absorb.
 */
@Component
public class RelayDaOutbox {

    private static final Logger LOG = LoggerFactory.getLogger(RelayDaOutbox.class);
    /** Only one instance of a service publishes at a time, so two relays never swap the order of a user's events. */
    private static final long TRAVA_DO_RELAY = 20_261_208L;
    private static final long ESPERA_KAFKA_SEGUNDOS = 10;

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final MensageriaProperties.Outbox configuracao;

    public RelayDaOutbox(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka, TransactionTemplate transacao,
                         Clock relogio, MensageriaProperties propriedades) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.transacao = transacao;
        this.relogio = relogio;
        this.configuracao = propriedades.outbox();
    }

    @Scheduled(fixedDelayString = "${volta.outbox.intervalo-ms:200}", initialDelay = 1000)
    void publicarAutomaticamente() {
        if (configuracao.relayAutomatico()) {
            publicarPendentes();
        }
    }

    /** @return how many events were published and marked in this round */
    public int publicarPendentes() {
        Integer publicados = transacao.execute(status -> {
            if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class,
                    TRAVA_DO_RELAY))) {
                return 0;
            }
            List<EventoPendente> pendentes = jdbc.query("""
                            SELECT evento_id, topico, chave, envelope::text AS envelope FROM outbox
                            WHERE publicado_em IS NULL ORDER BY sequencia LIMIT ?""",
                    (linha, n) -> new EventoPendente(linha.getObject("evento_id", UUID.class), linha.getString("topico"),
                            linha.getString("chave"), linha.getString("envelope")),
                    configuracao.lote());
            List<UUID> enviados = enviarEmOrdem(pendentes);
            marcarPublicados(enviados);
            return enviados.size();
        });
        return publicados == null ? 0 : publicados;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS, initialDelay = 1)
    void apagarPublicadosAntigos() {
        jdbc.update("DELETE FROM outbox WHERE publicado_em < ?",
                Timestamp.from(relogio.instant().minus(configuracao.retencaoPublicados())));
    }

    /** Sends the whole batch, then waits; it stops at the first failure so nothing after it is marked. */
    private List<UUID> enviarEmOrdem(List<EventoPendente> pendentes) {
        List<CompletableFuture<SendResult<String, String>>> envios = new ArrayList<>();
        List<UUID> enviados = new ArrayList<>();
        try {
            for (EventoPendente pendente : pendentes) {
                envios.add(kafka.send(pendente.topico(), pendente.chave(), pendente.envelope()));
            }
            for (int i = 0; i < envios.size(); i++) {
                envios.get(i).get(ESPERA_KAFKA_SEGUNDOS, TimeUnit.SECONDS);
                enviados.add(pendentes.get(i).eventoId());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            LOG.warn("Kafka indisponível: {} evento(s) seguem na outbox. {}", pendentes.size() - enviados.size(),
                    e.getMessage());
        }
        return enviados;
    }

    private void marcarPublicados(List<UUID> enviados) {
        Timestamp agora = Timestamp.from(relogio.instant());
        jdbc.batchUpdate("UPDATE outbox SET publicado_em = ? WHERE evento_id = ?",
                enviados.stream().map(id -> new Object[]{agora, id}).toList());
    }

    private record EventoPendente(UUID eventoId, String topico, String chave, String envelope) {
    }
}
