package br.pucminas.balcao.pagamentos.eventos;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The transactional outbox of section 11.5: the event is a row of the same transaction as the change, and Debezium
 * reads it from the log. The key of the message is the order, which keeps the events of one order in sequence.
 */
@Component
public class Outbox {

    private static final String AGREGADO = "pagamentos";

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final Clock relogio;

    public Outbox(JdbcTemplate jdbc, ObjectMapper json, Clock relogio) {
        this.jdbc = jdbc;
        this.json = json;
        this.relogio = relogio;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publicar(UUID pedidoId, Object dados) {
        publicar(pedidoId, dados, Rastro.atual());
    }

    /** The type of the event is the name of its record. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void publicar(UUID pedidoId, Object dados, String traceparent) {
        UUID id = UUID.randomUUID();
        String tipo = dados.getClass().getSimpleName();
        Instant agora = relogio.instant();
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("specversion", "1.0");
        envelope.put("id", id);
        envelope.put("source", "/balcao/" + AGREGADO);
        envelope.put("type", tipo);
        envelope.put("subject", pedidoId);
        envelope.put("time", agora.toString());
        envelope.put("datacontenttype", "application/json");
        envelope.put("data", dados);
        jdbc.update("""
                INSERT INTO outbox (id, aggregate_type, aggregate_id, type, payload, traceparent)
                VALUES (?, ?, ?, ?, ?::jsonb, ?)""", id, AGREGADO, pedidoId.toString(), tipo, escrever(envelope), traceparent);
    }

    /** Debezium reads the log, not the table, so old rows serve nobody. */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void limpar() {
        jdbc.update("DELETE FROM outbox WHERE criado_em < now() - interval '1 day'");
        jdbc.update("DELETE FROM evento_processado WHERE processado_em < now() - interval '30 days'");
    }

    private String escrever(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (JsonProcessingException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
