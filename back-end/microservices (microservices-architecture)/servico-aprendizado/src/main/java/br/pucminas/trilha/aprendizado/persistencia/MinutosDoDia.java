package br.pucminas.trilha.aprendizado.persistencia;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** RN09 seconds per student, lesson and day, the source of the MinutosAssistidosDoDia event. */
@Repository
public class MinutosDoDia {

    private final JdbcTemplate jdbc;

    public MinutosDoDia(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void somar(List<Parcela> parcelas) {
        jdbc.batchUpdate("""
                        INSERT INTO minutos_dia (aluno_id, aula_id, dia, curso_id, segundos) VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT (aluno_id, aula_id, dia) DO UPDATE
                        SET segundos = minutos_dia.segundos + EXCLUDED.segundos""",
                parcelas.stream().map(p -> new Object[]{p.alunoId(), p.aulaId(), Date.valueOf(p.dia()), p.cursoId(),
                        p.segundos()}).toList());
    }

    /** What already counted this month: seeds the Redis counter of RN09 when it is missing (T19). */
    public int contadosNoMes(String alunoId, String aulaId, LocalDate dia) {
        LocalDate inicio = dia.withDayOfMonth(1);
        Integer total = jdbc.queryForObject("""
                        SELECT COALESCE(SUM(segundos), 0) FROM minutos_dia
                        WHERE aluno_id = ? AND aula_id = ? AND dia >= ? AND dia < ?""", Integer.class,
                alunoId, aulaId, Date.valueOf(inicio), Date.valueOf(inicio.plusMonths(1)));
        return total == null ? 0 : total;
    }

    /** @return false if the day was already consolidated (by another instance, or before a restart) */
    public boolean marcarConsolidado(LocalDate dia, Instant agora) {
        return jdbc.update("INSERT INTO dia_consolidado (dia, consolidado_em) VALUES (?, ?) ON CONFLICT DO NOTHING",
                Date.valueOf(dia), Timestamp.from(agora)) == 1;
    }

    /** One line per student and course, with the origin of the enrollment (Repasses only splits subscriptions). */
    public List<TotalDoDia> totais(LocalDate dia) {
        return jdbc.query("""
                SELECT d.aluno_id, d.curso_id, SUM(d.segundos) AS segundos,
                       COALESCE((SELECT m.origem FROM matricula m WHERE m.aluno_id = d.aluno_id
                                 AND m.curso_id = d.curso_id ORDER BY m.criada_em DESC LIMIT 1), 'ASSINATURA') AS origem
                FROM minutos_dia d WHERE d.dia = ?
                GROUP BY d.aluno_id, d.curso_id HAVING SUM(d.segundos) > 0""",
                (rs, n) -> new TotalDoDia(rs.getString("aluno_id"), rs.getString("curso_id"), rs.getInt("segundos"),
                        rs.getString("origem")), Date.valueOf(dia));
    }

    public record Parcela(String alunoId, String cursoId, String aulaId, LocalDate dia, int segundos) {
    }

    public record TotalDoDia(String alunoId, String cursoId, int segundos, String origem) {
    }
}
