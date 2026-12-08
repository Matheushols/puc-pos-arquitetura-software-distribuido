package br.pucminas.pulso.acesso.persistencia;

import br.pucminas.pulso.acesso.dominio.Motivo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

/** Passes decided by the local list (RN14). Sending the same batch again does not duplicate them. */
@Repository
public class PassagemOfflineRepository {

    private final JdbcTemplate jdbc;

    public PassagemOfflineRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns false when the pass had already been received. */
    public boolean registrar(Long catracaId, Long alunoId, Instant ocorridaEm, boolean liberada, Motivo motivo) {
        return jdbc.update("""
                insert into acesso.passagem (catraca_id, aluno_id, ocorrida_em, decisao, motivo, modo)
                values (?, ?, ?, ?, ?, 'LISTA_LOCAL')
                on conflict (catraca_id, ocorrida_em, aluno_id) where modo = 'LISTA_LOCAL' do nothing
                """, catracaId, alunoId, Timestamp.from(ocorridaEm), liberada ? "LIBERADA" : "NEGADA",
                motivo == null ? null : motivo.name()) == 1;
    }
}
