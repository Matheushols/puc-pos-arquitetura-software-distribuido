package br.pucminas.hospeda.webhooks;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Section 10.3, outbox: the delivery is written in the same transaction as the booking change, so a notice is never
 * lost nor sent for a change that was rolled back. The dispatcher sends it later.
 */
@Component
public class OutboxWebhooks {

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    OutboxWebhooks(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** One delivery per subscription of the booking's partner that listens to {@code evento}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public int registrar(String parceiroId, EventoReserva evento, Map<String, Object> dados, Instant agora) {
        String corpo = serializar(evento, dados, agora);
        return jdbc.sql("""
                        INSERT INTO entrega_webhook (id, assinatura_id, evento, corpo, proxima_tentativa, status,
                                                     criada_em)
                        SELECT gen_random_uuid(), a.id, :evento, :corpo, :agora, 'PENDENTE', :agora
                          FROM assinatura_webhook a
                         WHERE a.parceiro_id = :parceiro
                           AND :evento = ANY (string_to_array(a.eventos, ','))""")
                .param("evento", evento.nome())
                .param("corpo", corpo)
                .param("agora", Timestamp.from(agora))
                .param("parceiro", parceiroId)
                .update();
    }

    private String serializar(EventoReserva evento, Map<String, Object> dados, Instant agora) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("evento", evento.nome());
        corpo.putAll(dados);
        corpo.put("ocorridoEm", agora.toString());
        try {
            return json.writeValueAsString(corpo);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
