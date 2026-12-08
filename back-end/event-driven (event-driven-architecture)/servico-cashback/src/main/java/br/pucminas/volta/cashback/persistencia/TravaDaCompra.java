package br.pucminas.volta.cashback.persistencia;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Facts about one purchase come from two topics and are consumed by two threads. Without this lock,
 * {@code CompraRegistrada} and an early {@code CompraAvaliada} could run at the same time, neither seeing the other's
 * row. The lock lives until the transaction ends, so the second reaction always sees what the first committed.
 */
@Component
public class TravaDaCompra {

    private final JdbcTemplate jdbc;

    public TravaDaCompra(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void travar(UUID compraId) {
        jdbc.query("SELECT pg_advisory_xact_lock(?)", resultado -> null,
                compraId.getMostSignificantBits() ^ compraId.getLeastSignificantBits());
    }
}
