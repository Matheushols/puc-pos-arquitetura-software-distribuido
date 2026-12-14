package br.pucminas.chave.financeiro.infraestrutura.persistencia;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
import br.pucminas.chave.financeiro.dominio.Repasse;
import br.pucminas.chave.financeiro.dominio.RepasseId;
import br.pucminas.chave.financeiro.dominio.Repasses;
import br.pucminas.chave.financeiro.dominio.StatusRepasse;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class RepassesJdbc implements Repasses {

    private final JdbcClient jdbc;

    RepassesJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Repasse> porId(RepasseId id) {
        return jdbc.sql("SELECT * FROM financeiro.repasse WHERE id = ?").param(id.valor())
                .query(this::mapear).optional();
    }

    @Override
    public boolean existeParaCobranca(CobrancaId cobrancaId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM financeiro.repasse WHERE cobranca_id = ?)")
                .param(cobrancaId.valor()).query(Boolean.class).single();
    }

    @Override
    public List<Repasse> doProprietario(PessoaId proprietario) {
        return jdbc.sql("SELECT * FROM financeiro.repasse WHERE proprietario_id = ? ORDER BY previsto")
                .param(proprietario.valor()).query(this::mapear).list();
    }

    @Override
    public List<RepasseId> previstosAte(LocalDate data) {
        return jdbc.sql("SELECT id FROM financeiro.repasse WHERE status = 'PREVISTO' AND previsto <= ?")
                .param(Date.valueOf(data))
                .query((rs, linha) -> new RepasseId(rs.getObject("id", UUID.class))).list();
    }

    @Override
    public void salvar(Repasse r) {
        if (r.versao() == 0) {
            jdbc.sql("""
                            INSERT INTO financeiro.repasse (id, cobranca_id, contrato_id, proprietario_id, bruto, taxa,
                                   liquido, previsto, status, versao)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1)""")
                    .params(r.id().valor(), r.cobrancaId().valor(), r.contratoId().valor(), r.proprietario().valor(),
                            r.bruto().valor(), r.taxa().valor(), r.liquido().valor(), r.previsto(), r.status().name())
                    .update();
            return;
        }
        int linhas = jdbc.sql("""
                        UPDATE financeiro.repasse SET status = ?, versao = versao + 1 WHERE id = ? AND versao = ?""")
                .params(r.status().name(), r.id().valor(), r.versao())
                .update();
        if (linhas == 0) throw new OptimisticLockingFailureException("Repasse " + r.id() + " mudou");
    }

    private Repasse mapear(ResultSet rs, int linha) throws SQLException {
        return Repasse.reconstituir(
                new RepasseId(rs.getObject("id", UUID.class)),
                new CobrancaId(rs.getObject("cobranca_id", UUID.class)),
                new ContratoId(rs.getObject("contrato_id", UUID.class)),
                new PessoaId(rs.getObject("proprietario_id", UUID.class)),
                Dinheiro.de(rs.getBigDecimal("bruto")),
                Dinheiro.de(rs.getBigDecimal("taxa")),
                Dinheiro.de(rs.getBigDecimal("liquido")),
                rs.getDate("previsto").toLocalDate(),
                StatusRepasse.valueOf(rs.getString("status")),
                rs.getLong("versao"));
    }
}
