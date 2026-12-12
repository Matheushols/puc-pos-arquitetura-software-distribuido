package br.pucminas.trilha.assinaturas.persistencia;

import br.pucminas.trilha.assinaturas.dominio.CompraAvulsa;
import br.pucminas.trilha.assinaturas.dominio.StatusCompra;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeCompras {

    private static final RowMapper<CompraAvulsa> LINHA = (rs, n) -> new CompraAvulsa(
            rs.getObject("id", UUID.class), rs.getString("aluno_id"), rs.getString("curso_id"),
            rs.getBigDecimal("valor"), rs.getTimestamp("criada_em").toInstant(),
            rs.getTimestamp("paga_em") == null ? null : rs.getTimestamp("paga_em").toInstant(),
            StatusCompra.valueOf(rs.getString("status")));

    private final JdbcTemplate jdbc;

    public RepositorioDeCompras(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void salvar(CompraAvulsa c) {
        jdbc.update("""
                        INSERT INTO compra_avulsa (id, aluno_id, curso_id, valor, criada_em, paga_em, status)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (id) DO UPDATE SET paga_em = EXCLUDED.paga_em, status = EXCLUDED.status""",
                c.id(), c.alunoId(), c.cursoId(), c.valor(), Timestamp.from(c.criadaEm()),
                c.pagaEm() == null ? null : Timestamp.from(c.pagaEm()), c.status().name());
    }

    public Optional<CompraAvulsa> buscarParaAlterar(UUID id) {
        return jdbc.query("SELECT * FROM compra_avulsa WHERE id = ? FOR UPDATE", LINHA, id).stream().findFirst();
    }

    public boolean existeVigente(String alunoId, String cursoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM compra_avulsa WHERE aluno_id = ? AND curso_id = ?
                               AND status IN ('PENDENTE', 'PAGA'))""", Boolean.class, alunoId, cursoId));
    }

    public Optional<CompraAvulsa> pagaDo(String alunoId, String cursoId) {
        return jdbc.query("SELECT * FROM compra_avulsa WHERE aluno_id = ? AND curso_id = ? AND status = 'PAGA'",
                LINHA, alunoId, cursoId).stream().findFirst();
    }

    public List<CompraAvulsa> doAluno(String alunoId) {
        return jdbc.query("SELECT * FROM compra_avulsa WHERE aluno_id = ? ORDER BY criada_em DESC", LINHA, alunoId);
    }
}
