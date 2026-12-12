package br.pucminas.trilha.aprendizado.persistencia;

import br.pucminas.trilha.aprendizado.dominio.Matricula;
import br.pucminas.trilha.aprendizado.dominio.ProgressoDaAula;
import br.pucminas.trilha.aprendizado.dominio.StatusMatricula;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class Matriculas {

    private static final RowMapper<Matricula> LINHA = (rs, n) -> new Matricula(
            rs.getObject("id", UUID.class), rs.getString("aluno_id"), rs.getString("curso_id"),
            rs.getString("origem"), StatusMatricula.valueOf(rs.getString("status")),
            rs.getBigDecimal("percentual").doubleValue(), rs.getBoolean("liberou_avaliacao"),
            rs.getTimestamp("criada_em").toInstant(),
            rs.getTimestamp("concluida_em") == null ? null : rs.getTimestamp("concluida_em").toInstant());

    private final JdbcTemplate jdbc;

    public Matriculas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void salvar(Matricula m) {
        jdbc.update("""
                        INSERT INTO matricula (id, aluno_id, curso_id, origem, status, percentual, liberou_avaliacao,
                                               criada_em, concluida_em)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (id) DO UPDATE SET status = EXCLUDED.status, percentual = EXCLUDED.percentual,
                            liberou_avaliacao = EXCLUDED.liberou_avaliacao, concluida_em = EXCLUDED.concluida_em""",
                m.id(), m.alunoId(), m.cursoId(), m.origem(), m.status().name(), BigDecimal.valueOf(m.percentual()),
                m.liberouAvaliacao(), Timestamp.from(m.criadaEm()),
                m.concluidaEm() == null ? null : Timestamp.from(m.concluidaEm()));
    }

    public Optional<Matricula> buscar(UUID id) {
        return jdbc.query("SELECT * FROM matricula WHERE id = ?", LINHA, id).stream().findFirst();
    }

    /** Locks the row: two progress reports of the same enrollment never conclude the course twice. */
    public Optional<Matricula> buscarParaAlterar(UUID id) {
        return jdbc.query("SELECT * FROM matricula WHERE id = ? FOR UPDATE", LINHA, id).stream().findFirst();
    }

    public Optional<Matricula> vigente(String alunoId, String cursoId) {
        return jdbc.query("SELECT * FROM matricula WHERE aluno_id = ? AND curso_id = ? AND status <> 'REVOGADA'",
                LINHA, alunoId, cursoId).stream().findFirst();
    }

    public List<Matricula> doAluno(String alunoId) {
        return jdbc.query("SELECT * FROM matricula WHERE aluno_id = ? ORDER BY criada_em DESC", LINHA, alunoId);
    }

    public List<Matricula> vigentesPorOrigem(String alunoId, String origem) {
        return jdbc.query("""
                SELECT * FROM matricula WHERE aluno_id = ? AND origem = ? AND status <> 'REVOGADA' FOR UPDATE""",
                LINHA, alunoId, origem);
    }

    public Map<String, ProgressoDaAula> progresso(UUID matriculaId) {
        Map<String, ProgressoDaAula> progresso = new LinkedHashMap<>();
        jdbc.query("SELECT * FROM progresso_aula WHERE matricula_id = ?", rs -> {
            progresso.put(rs.getString("aula_id"), new ProgressoDaAula(rs.getString("aula_id"),
                    rs.getInt("ultima_posicao"), rs.getInt("segundos_assistidos"), rs.getBoolean("concluida")));
        }, matriculaId);
        return progresso;
    }

    /** Never moves a lesson back: a late flush from Redis cannot undo a conclusion written before. */
    public void gravarProgresso(UUID matriculaId, Collection<ProgressoDaAula> aulas, Instant agora) {
        jdbc.batchUpdate("""
                        INSERT INTO progresso_aula (matricula_id, aula_id, ultima_posicao, segundos_assistidos,
                                                    concluida, atualizado_em)
                        VALUES (?, ?, ?, ?, ?, ?)
                        ON CONFLICT (matricula_id, aula_id) DO UPDATE SET ultima_posicao = EXCLUDED.ultima_posicao,
                            segundos_assistidos = GREATEST(progresso_aula.segundos_assistidos,
                                                           EXCLUDED.segundos_assistidos),
                            concluida = progresso_aula.concluida OR EXCLUDED.concluida,
                            atualizado_em = EXCLUDED.atualizado_em""",
                aulas.stream().map(a -> new Object[]{matriculaId, a.aulaId(), a.ultimaPosicao(),
                        a.segundosAssistidos(), a.concluida(), Timestamp.from(agora)}).toList());
    }

    public void atualizarPercentual(UUID matriculaId, double percentual) {
        jdbc.update("UPDATE matricula SET percentual = GREATEST(percentual, ?) WHERE id = ?",
                BigDecimal.valueOf(percentual), matriculaId);
    }
}
