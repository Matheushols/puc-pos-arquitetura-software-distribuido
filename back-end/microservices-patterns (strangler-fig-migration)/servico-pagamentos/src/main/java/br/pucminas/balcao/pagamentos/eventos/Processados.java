package br.pucminas.balcao.pagamentos.eventos;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/** Idempotent consumer (section 11.5): the event is recorded and applied in one transaction, or neither happens. */
@Component
public class Processados {

    private static final String CONSUMIDOR = "pagamentos";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;

    public Processados(JdbcTemplate jdbc, TransactionTemplate transacao) {
        this.jdbc = jdbc;
        this.transacao = transacao;
    }

    /** Returns false when the event had already been applied. */
    public boolean umaVez(UUID eventoId, Runnable efeito) {
        return Boolean.TRUE.equals(transacao.execute(status -> {
            int novas = jdbc.update("""
                    INSERT INTO evento_processado (consumidor, evento_id) VALUES (?, ?)
                    ON CONFLICT DO NOTHING""", CONSUMIDOR, eventoId);
            if (novas == 0) {
                return false;
            }
            efeito.run();
            return true;
        }));
    }

    public boolean contem(UUID eventoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM evento_processado WHERE consumidor = ? AND evento_id = ?)",
                Boolean.class, CONSUMIDOR, eventoId));
    }
}
