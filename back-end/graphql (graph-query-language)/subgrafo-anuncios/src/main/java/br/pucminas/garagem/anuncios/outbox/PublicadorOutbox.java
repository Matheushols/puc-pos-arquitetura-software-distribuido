package br.pucminas.garagem.anuncios.outbox;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Moves the outbox to the Redis Stream, in order. An event is marked only after Redis accepts it, so it may be sent
 * twice but never lost. The consumer drops repetitions by the outbox id.
 */
@Component
@ConditionalOnProperty("garagem.outbox.ativo")
public class PublicadorOutbox {

    public static final String STREAM = "garagem:precos";

    private static final Logger LOG = LoggerFactory.getLogger(PublicadorOutbox.class);
    private static final int LOTE = 200;

    private final JdbcClient jdbc;
    private final StringRedisTemplate redis;
    private final TransactionTemplate transacao;

    PublicadorOutbox(JdbcClient jdbc, StringRedisTemplate redis, TransactionTemplate transacao) {
        this.jdbc = jdbc;
        this.redis = redis;
        this.transacao = transacao;
    }

    @Scheduled(fixedDelayString = "${garagem.outbox.intervalo}")
    void publicar() {
        try {
            transacao.executeWithoutResult(estado -> publicarLote());
        } catch (DataAccessException e) {
            LOG.warn("outbox: nova tentativa em instantes ({})", e.getMostSpecificCause().getMessage());
        }
    }

    /** Keeps 30 days: enough to rebuild the stream and the copies kept by the other subgraph. */
    @Scheduled(cron = "0 40 3 * * *")
    void limpar() {
        jdbc.sql("DELETE FROM outbox WHERE publicado_em < now() - interval '30 days'").update();
    }

    private void publicarLote() {
        if (!souOUnicoPublicador()) {
            return;
        }
        devolverSeOStreamSumiu();
        List<Evento> pendentes = jdbc.sql("""
                SELECT id, anuncio_id::text, tipo, dados::text, criado_em FROM outbox
                WHERE publicado_em IS NULL ORDER BY id LIMIT :lote
                """).param("lote", LOTE).query(Evento.class).list();
        for (Evento evento : pendentes) {
            redis.opsForStream().add(StreamRecords.string(evento.campos()).withStreamKey(STREAM));
            jdbc.sql("UPDATE outbox SET publicado_em = now() WHERE id = :id").param("id", evento.id()).update();
        }
    }

    /** With more than one instance, only one publishes at a time and the order is kept. */
    private boolean souOUnicoPublicador() {
        return jdbc.sql("SELECT pg_try_advisory_xact_lock(hashtext('garagem.outbox'))")
                .query(Boolean.class).single();
    }

    /** Redis is never the source of truth: if its data is gone, the kept events are sent again. */
    private void devolverSeOStreamSumiu() {
        if (Boolean.TRUE.equals(redis.hasKey(STREAM))) {
            return;
        }
        int devolvidos = jdbc.sql("UPDATE outbox SET publicado_em = NULL WHERE publicado_em IS NOT NULL").update();
        if (devolvidos > 0) {
            LOG.warn("outbox: stream {} não existe mais, {} eventos serão reenviados", STREAM, devolvidos);
        }
    }

    record Evento(long id, String anuncioId, String tipo, String dados, OffsetDateTime criadoEm) {

        Map<String, String> campos() {
            return Map.of("eventoId", Long.toString(id), "anuncioId", anuncioId, "tipo", tipo, "dados", dados,
                    "ocorridoEm", criadoEm.toInstant().toString());
        }
    }
}
