package br.pucminas.trilha.plataforma.consumo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/**
 * The {@code evento_processado} table: the event is recorded and applied in one transaction, so either both happen
 * or neither does.
 */
public class RegistroJdbc implements RegistroDeProcessados {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;

    public RegistroJdbc(JdbcTemplate jdbc, TransactionTemplate transacao) {
        this.jdbc = jdbc;
        this.transacao = transacao;
    }

    @Override
    public boolean executarUmaVez(String consumidor, UUID eventoId, Runnable efeito) {
        return Boolean.TRUE.equals(transacao.execute(status -> {
            int inseridas = jdbc.update("""
                    INSERT INTO evento_processado (consumidor, evento_id) VALUES (?, ?)
                    ON CONFLICT (consumidor, evento_id) DO NOTHING""", consumidor, eventoId);
            if (inseridas == 0) {
                return false;
            }
            efeito.run();
            return true;
        }));
    }
}
