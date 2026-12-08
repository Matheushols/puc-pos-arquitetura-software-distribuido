package br.pucminas.pulso.acesso.persistencia;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Serializes the decisions about the same student until the transaction ends, so two turnstiles
 * read at the same instant cannot both let the same card in (RN12, step 5).
 */
@Repository
public class TravaPorAluno {

    private final JdbcTemplate jdbc;

    public TravaPorAluno(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void travar(Long alunoId) {
        jdbc.query("select pg_advisory_xact_lock(?)", linha -> null, alunoId);
    }
}
