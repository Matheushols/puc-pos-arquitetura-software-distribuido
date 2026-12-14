package br.pucminas.chave.financeiro.infraestrutura.persistencia;

import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.financeiro.dominio.Cobranca;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
import br.pucminas.chave.financeiro.dominio.Cobrancas;
import br.pucminas.chave.financeiro.dominio.EncargosAtraso;
import br.pucminas.chave.financeiro.dominio.StatusCobranca;
import br.pucminas.chave.financeiro.dominio.TipoCobranca;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class CobrancasJdbc implements Cobrancas {

    private final JdbcClient jdbc;

    CobrancasJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Cobranca> porId(CobrancaId id) {
        return jdbc.sql("SELECT * FROM financeiro.cobranca WHERE id = ?").param(id.valor())
                .query(this::mapear).optional();
    }

    @Override
    public List<Cobranca> doContrato(ContratoId contratoId) {
        return jdbc.sql("SELECT * FROM financeiro.cobranca WHERE contrato_id = ? ORDER BY vencimento, competencia")
                .param(contratoId.valor()).query(this::mapear).list();
    }

    @Override
    public List<Cobranca> emAbertoDoContrato(ContratoId contratoId) {
        return jdbc.sql("""
                        SELECT * FROM financeiro.cobranca
                         WHERE contrato_id = ? AND status IN ('ABERTA', 'VENCIDA') ORDER BY vencimento""")
                .param(contratoId.valor()).query(this::mapear).list();
    }

    @Override
    public boolean existeAluguel(ContratoId contratoId, Competencia competencia) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM financeiro.cobranca
                                        WHERE contrato_id = ? AND competencia = ? AND tipo = 'ALUGUEL')""")
                .params(contratoId.valor(), competencia.toString()).query(Boolean.class).single();
    }

    @Override
    public List<CobrancaId> abertasComVencimentoAntesDe(LocalDate data) {
        return jdbc.sql("SELECT id FROM financeiro.cobranca WHERE status = 'ABERTA' AND vencimento < ?")
                .param(Date.valueOf(data))
                .query((rs, linha) -> new CobrancaId(rs.getObject("id", UUID.class))).list();
    }

    @Override
    public void salvar(Cobranca c) {
        BigDecimal pago = c.valorPago() == null ? null : c.valorPago().valor();
        BigDecimal multa = c.encargos() == null ? null : c.encargos().multa().valor();
        BigDecimal juros = c.encargos() == null ? null : c.encargos().juros().valor();
        if (c.versao() == 0) {
            jdbc.sql("""
                            INSERT INTO financeiro.cobranca (id, contrato_id, competencia, tipo, descricao, valor,
                                   vencimento, multa_pct, juros_mes_pct, status, quitada_em, valor_pago, multa, juros,
                                   versao)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)""")
                    .params(c.id().valor(), c.contratoId().valor(), c.competencia().toString(), c.tipo().name(),
                            c.descricao(), c.valor().valor(), c.vencimento(), c.multaPct(), c.jurosMesPct(),
                            c.status().name(), c.quitadaEm(), pago, multa, juros)
                    .update();
            return;
        }
        int linhas = jdbc.sql("""
                        UPDATE financeiro.cobranca SET status = ?, quitada_em = ?, valor_pago = ?, multa = ?, juros = ?,
                               versao = versao + 1
                         WHERE id = ? AND versao = ?""")
                .params(c.status().name(), c.quitadaEm(), pago, multa, juros, c.id().valor(), c.versao())
                .update();
        if (linhas == 0) throw new OptimisticLockingFailureException("Cobrança " + c.id() + " mudou");
    }

    private Cobranca mapear(ResultSet rs, int linha) throws SQLException {
        BigDecimal multa = rs.getBigDecimal("multa");
        BigDecimal pago = rs.getBigDecimal("valor_pago");
        Date quitadaEm = rs.getDate("quitada_em");
        return Cobranca.reconstituir(
                new CobrancaId(rs.getObject("id", UUID.class)),
                new ContratoId(rs.getObject("contrato_id", UUID.class)),
                Competencia.de(rs.getString("competencia")),
                TipoCobranca.valueOf(rs.getString("tipo")),
                rs.getString("descricao"),
                Dinheiro.de(rs.getBigDecimal("valor")),
                rs.getDate("vencimento").toLocalDate(),
                rs.getBigDecimal("multa_pct"),
                rs.getBigDecimal("juros_mes_pct"),
                StatusCobranca.valueOf(rs.getString("status")),
                quitadaEm == null ? null : quitadaEm.toLocalDate(),
                pago == null ? null : Dinheiro.de(pago),
                multa == null ? null : new EncargosAtraso(Dinheiro.de(multa), Dinheiro.de(rs.getBigDecimal("juros"))),
                rs.getLong("versao"));
    }
}
