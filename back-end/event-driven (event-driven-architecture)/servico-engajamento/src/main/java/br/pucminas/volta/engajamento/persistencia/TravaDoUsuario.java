package br.pucminas.volta.engajamento.persistencia;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * {@code UsuarioCadastrado} (topic carteira) and {@code CompraConfirmada} (topic compras) of the same user are
 * consumed by different threads. Both decide the referral bonus, so they take turns until the transaction ends.
 */
@Component
public class TravaDoUsuario {

    private final JdbcTemplate jdbc;

    public TravaDoUsuario(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void travar(UUID usuarioId) {
        jdbc.query("SELECT pg_advisory_xact_lock(?)", resultado -> null,
                usuarioId.getMostSignificantBits() ^ usuarioId.getLeastSignificantBits());
    }
}
