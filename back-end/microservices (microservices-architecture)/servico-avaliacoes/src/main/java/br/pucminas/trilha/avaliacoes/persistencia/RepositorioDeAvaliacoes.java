package br.pucminas.trilha.avaliacoes.persistencia;

import br.pucminas.trilha.avaliacoes.dominio.Avaliacao;
import br.pucminas.trilha.avaliacoes.dominio.Moderacao;
import br.pucminas.trilha.avaliacoes.dominio.NotaDoCurso;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeAvaliacoes {

    private static final RowMapper<Avaliacao> LINHA = (rs, n) -> new Avaliacao(
            rs.getObject("id", UUID.class), rs.getString("aluno_id"), rs.getString("curso_id"), rs.getInt("nota"),
            rs.getString("comentario"), Moderacao.valueOf(rs.getString("moderacao")),
            rs.getTimestamp("criada_em").toInstant(), rs.getTimestamp("atualizada_em").toInstant());

    private final JdbcTemplate jdbc;

    public RepositorioDeAvaliacoes(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void salvar(Avaliacao a) {
        jdbc.update("""
                        INSERT INTO avaliacao (id, aluno_id, curso_id, nota, comentario, moderacao, criada_em,
                                               atualizada_em)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (id) DO UPDATE SET nota = EXCLUDED.nota, comentario = EXCLUDED.comentario,
                            moderacao = EXCLUDED.moderacao, atualizada_em = EXCLUDED.atualizada_em""",
                a.id(), a.alunoId(), a.cursoId(), a.nota(), a.comentario(), a.moderacao().name(),
                Timestamp.from(a.criadaEm()), Timestamp.from(a.atualizadaEm()));
    }

    public Optional<Avaliacao> doAluno(String alunoId, String cursoId) {
        return jdbc.query("SELECT * FROM avaliacao WHERE aluno_id = ? AND curso_id = ? FOR UPDATE", LINHA,
                alunoId, cursoId).stream().findFirst();
    }

    public Optional<Avaliacao> buscar(UUID id) {
        return jdbc.query("SELECT * FROM avaliacao WHERE id = ? FOR UPDATE", LINHA, id).stream().findFirst();
    }

    public List<Avaliacao> doCurso(String cursoId, int limite) {
        return jdbc.query("SELECT * FROM avaliacao WHERE curso_id = ? ORDER BY atualizada_em DESC LIMIT ?", LINHA,
                cursoId, limite);
    }

    public NotaDoCurso nota(String cursoId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(nota), 0), count(*) FROM avaliacao WHERE curso_id = ?",
                (rs, n) -> NotaDoCurso.de(cursoId, rs.getLong(1), rs.getInt(2)), cursoId);
    }

    /** Serializes the reviews of one course, so the published grade is always computed after the last change. */
    public void travarCurso(String cursoId) {
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))::text", String.class, cursoId);
    }

    public void tornarElegivel(String alunoId, String cursoId, double percentual) {
        jdbc.update("""
                INSERT INTO elegivel (aluno_id, curso_id, percentual, ativo) VALUES (?, ?, ?, true)
                ON CONFLICT (aluno_id, curso_id) DO UPDATE
                SET percentual = GREATEST(elegivel.percentual, EXCLUDED.percentual), ativo = true""",
                alunoId, cursoId, BigDecimal.valueOf(percentual));
    }

    public void retirarElegibilidade(String alunoId, String cursoId) {
        jdbc.update("UPDATE elegivel SET ativo = false WHERE aluno_id = ? AND curso_id = ?", alunoId, cursoId);
    }

    public boolean elegivel(String alunoId, String cursoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM elegivel WHERE aluno_id = ? AND curso_id = ? AND ativo)",
                Boolean.class, alunoId, cursoId));
    }
}
