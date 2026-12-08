package br.pucminas.volta.mensageria.consumo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** The {@code evento_processado} table: the guarantee that an event takes effect once per consumer (section 10.2). */
@Component
public class EventosProcessados {

    private final JdbcTemplate jdbc;

    public EventosProcessados(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** @return false if this consumer already processed the event: the caller must not apply it again */
    boolean registrar(String consumidor, UUID eventoId) {
        return jdbc.update("""
                INSERT INTO evento_processado (consumidor, evento_id) VALUES (?, ?)
                ON CONFLICT (consumidor, evento_id) DO NOTHING""", consumidor, eventoId) == 1;
    }
}
