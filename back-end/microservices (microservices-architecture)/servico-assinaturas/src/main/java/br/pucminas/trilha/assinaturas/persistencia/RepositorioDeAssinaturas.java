package br.pucminas.trilha.assinaturas.persistencia;

import br.pucminas.trilha.assinaturas.dominio.Assinatura;
import br.pucminas.trilha.assinaturas.dominio.StatusAssinatura;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeAssinaturas {

    private static final RowMapper<Assinatura> LINHA = (rs, n) -> new Assinatura(
            rs.getObject("id", UUID.class), rs.getString("aluno_id"), rs.getBigDecimal("valor"),
            data(rs.getDate("inicio")), data(rs.getDate("proxima_cobranca")), data(rs.getDate("proxima_tentativa")),
            rs.getInt("tentativas"), StatusAssinatura.valueOf(rs.getString("status")),
            rs.getTimestamp("criada_em").toInstant());

    private final JdbcTemplate jdbc;

    public RepositorioDeAssinaturas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void salvar(Assinatura a) {
        jdbc.update("""
                        INSERT INTO assinatura (id, aluno_id, valor, inicio, proxima_cobranca, proxima_tentativa,
                                                tentativas, status, criada_em)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (id) DO UPDATE SET inicio = EXCLUDED.inicio,
                            proxima_cobranca = EXCLUDED.proxima_cobranca, proxima_tentativa = EXCLUDED.proxima_tentativa,
                            tentativas = EXCLUDED.tentativas, status = EXCLUDED.status""",
                a.id(), a.alunoId(), a.valor(), sql(a.inicio()), sql(a.proximaCobranca()), sql(a.proximaTentativa()),
                a.tentativas(), a.status().name(), Timestamp.from(a.criadaEm()));
    }

    /** Locks the row: the webhook and the renewal job never decide the same subscription at the same time. */
    public Optional<Assinatura> buscarParaAlterar(UUID id) {
        return jdbc.query("SELECT * FROM assinatura WHERE id = ? FOR UPDATE", LINHA, id).stream().findFirst();
    }

    /** The current subscription of the student: the most recent one that is not over. */
    public Optional<Assinatura> vigenteDo(String alunoId) {
        return jdbc.query("""
                SELECT * FROM assinatura WHERE aluno_id = ?
                  AND status IN ('PENDENTE', 'ATIVA', 'EM_ATRASO', 'SUSPENSA', 'CANCELADA')
                ORDER BY criada_em DESC LIMIT 1""", LINHA, alunoId).stream().findFirst();
    }

    public Optional<Assinatura> maisRecenteDo(String alunoId) {
        return jdbc.query("SELECT * FROM assinatura WHERE aluno_id = ? ORDER BY criada_em DESC LIMIT 1", LINHA, alunoId)
                .stream().findFirst();
    }

    /** Candidates for the renewal job: the domain decides which ones are really due. */
    public List<UUID> comCobrancaAte(LocalDate hoje) {
        return jdbc.queryForList("""
                SELECT id FROM assinatura
                WHERE (status = 'ATIVA' AND proxima_cobranca <= ?)
                   OR (status = 'EM_ATRASO' AND proxima_tentativa <= ?)
                   OR (status = 'CANCELADA' AND proxima_cobranca <= ?)""", UUID.class, sql(hoje), sql(hoje), sql(hoje));
    }

    private static Date sql(LocalDate data) {
        return data == null ? null : Date.valueOf(data);
    }

    private static LocalDate data(Date data) {
        return data == null ? null : data.toLocalDate();
    }
}
