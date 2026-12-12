package br.pucminas.trilha.repasses.persistencia;

import br.pucminas.trilha.repasses.dominio.Competencia;
import br.pucminas.trilha.repasses.dominio.StatusLancamento;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The ledger of Repasses: courses, subscription revenue, minutes, entries and closings. */
@Repository
public class Livro {

    private final JdbcTemplate jdbc;

    public Livro(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void registrarCurso(String cursoId, String instrutorId, String titulo) {
        jdbc.update("""
                INSERT INTO curso (curso_id, instrutor_id, titulo) VALUES (?, ?, ?)
                ON CONFLICT (curso_id) DO UPDATE SET instrutor_id = EXCLUDED.instrutor_id, titulo = EXCLUDED.titulo""",
                cursoId, instrutorId, titulo);
    }

    public Optional<String> instrutorDo(String cursoId) {
        return jdbc.queryForList("SELECT instrutor_id FROM curso WHERE curso_id = ?", String.class, cursoId).stream()
                .findFirst();
    }

    /** @return false if the same sale had already made an entry */
    public boolean lancar(String instrutorId, String competencia, String origem, String origemId, String cursoId,
                          BigDecimal valor, StatusLancamento status, Instant agora, Instant confirmarEm) {
        return jdbc.update("""
                        INSERT INTO lancamento_repasse (id, instrutor_id, competencia, origem, origem_id, curso_id, valor,
                                                        status, criado_em, confirmar_em)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (origem, origem_id) DO NOTHING""",
                UUID.randomUUID(), instrutorId, competencia, origem, origemId, cursoId, valor, status.name(),
                Timestamp.from(agora), confirmarEm == null ? null : Timestamp.from(confirmarEm)) == 1;
    }

    /** Only a provisional entry is cancelled: once confirmed, the refund window had closed. */
    public int cancelar(String origem, String origemId) {
        return jdbc.update("""
                UPDATE lancamento_repasse SET status = 'CANCELADO'
                WHERE origem = ? AND origem_id = ? AND status = 'PROVISORIO'""", origem, origemId);
    }

    public int confirmarVencidos(Instant agora) {
        return jdbc.update("""
                UPDATE lancamento_repasse SET status = 'CONFIRMADO'
                WHERE status = 'PROVISORIO' AND confirmar_em <= ?""", Timestamp.from(agora));
    }

    public void registrarReceita(UUID cobrancaId, UUID assinaturaId, String competencia, BigDecimal valor) {
        jdbc.update("""
                INSERT INTO receita_assinatura (cobranca_id, assinatura_id, competencia, valor)
                VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING""", cobrancaId, assinaturaId, competencia, valor);
    }

    /** The refund of a subscription takes its first charge out of the revenue, if the month is still open. */
    public void estornarReceita(UUID assinaturaId) {
        jdbc.update("""
                UPDATE receita_assinatura SET estornada = true
                WHERE cobranca_id = (SELECT r.cobranca_id FROM receita_assinatura r
                                     WHERE r.assinatura_id = ? AND NOT r.estornada
                                       AND NOT EXISTS (SELECT 1 FROM fechamento_mes f WHERE f.competencia = r.competencia)
                                     ORDER BY r.competencia LIMIT 1)""", assinaturaId);
    }

    public BigDecimal receitaBruta(String competencia) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(valor), 0) FROM receita_assinatura WHERE competencia = ? AND NOT estornada""",
                BigDecimal.class, competencia);
    }

    public void somarMinutos(String instrutorId, String cursoId, LocalDate dia, int segundos) {
        jdbc.update("""
                INSERT INTO minutos_mes (instrutor_id, curso_id, competencia, segundos) VALUES (?, ?, ?, ?)
                ON CONFLICT (instrutor_id, curso_id, competencia)
                DO UPDATE SET segundos = minutos_mes.segundos + EXCLUDED.segundos""",
                instrutorId, cursoId, dia.toString().substring(0, 7), segundos);
    }

    public List<MinutosDoInstrutor> minutosPorInstrutor(String competencia) {
        return jdbc.query("""
                SELECT instrutor_id, SUM(segundos) / 60 AS minutos FROM minutos_mes WHERE competencia = ?
                GROUP BY instrutor_id HAVING SUM(segundos) >= 60""",
                (rs, n) -> new MinutosDoInstrutor(rs.getString(1), rs.getLong(2)), competencia);
    }

    public boolean jaFechado(String competencia) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM fechamento_mes WHERE competencia = ?)", Boolean.class, competencia));
    }

    public void travarFechamento(String competencia) {
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtext(?))::text", String.class, "fechamento-" + competencia);
    }

    public void registrarFechamento(String competencia, BigDecimal receitaLiquida, BigDecimal fundo,
                                    long minutosTotais, Instant agora) {
        jdbc.update("""
                INSERT INTO fechamento_mes (competencia, receita_liquida_assinaturas, fundo, minutos_totais, status,
                                            fechado_em)
                VALUES (?, ?, ?, ?, 'FECHADO', ?)""", competencia, receitaLiquida, fundo, minutosTotais,
                Timestamp.from(agora));
    }

    /** Sales still inside the 7 days on closing day go to the next month: only confirmed money is paid. */
    public void adiarProvisorios(String competencia) {
        jdbc.update("UPDATE lancamento_repasse SET competencia = ? WHERE competencia = ? AND status = 'PROVISORIO'",
                Competencia.seguinte(competencia), competencia);
    }

    public void pagarConfirmados(String competencia) {
        jdbc.update("UPDATE lancamento_repasse SET status = 'PAGO' WHERE competencia = ? AND status = 'CONFIRMADO'",
                competencia);
    }

    public List<TotalDoInstrutor> totaisPagos(String competencia) {
        return jdbc.query("""
                SELECT instrutor_id, SUM(valor) FROM lancamento_repasse WHERE competencia = ? AND status = 'PAGO'
                GROUP BY instrutor_id""",
                (rs, n) -> new TotalDoInstrutor(rs.getString(1), rs.getBigDecimal(2)), competencia);
    }

    public List<Lancamento> extrato(String instrutorId, String competencia) {
        return jdbc.query("""
                SELECT l.*, c.titulo FROM lancamento_repasse l LEFT JOIN curso c ON c.curso_id = l.curso_id
                WHERE l.instrutor_id = ? AND l.competencia = ? ORDER BY l.criado_em""",
                (rs, n) -> new Lancamento(rs.getObject("id", UUID.class), rs.getString("origem"),
                        rs.getString("curso_id"), rs.getString("titulo"), rs.getBigDecimal("valor"),
                        StatusLancamento.valueOf(rs.getString("status")), rs.getTimestamp("criado_em").toInstant()),
                instrutorId, competencia);
    }

    public Optional<Fechamento> fechamento(String competencia) {
        return jdbc.query("SELECT * FROM fechamento_mes WHERE competencia = ?",
                (rs, n) -> new Fechamento(rs.getString("competencia"), rs.getBigDecimal("receita_liquida_assinaturas"),
                        rs.getBigDecimal("fundo"), rs.getLong("minutos_totais"), rs.getString("status")),
                competencia).stream().findFirst();
    }

    public record MinutosDoInstrutor(String instrutorId, long minutos) {
    }

    public record TotalDoInstrutor(String instrutorId, BigDecimal total) {
    }

    public record Lancamento(UUID id, String origem, String cursoId, String tituloCurso, BigDecimal valor,
                             StatusLancamento status, Instant criadoEm) {
    }

    public record Fechamento(String competencia, BigDecimal receitaLiquidaAssinaturas, BigDecimal fundo,
                             long minutosTotais, String status) {
    }
}
