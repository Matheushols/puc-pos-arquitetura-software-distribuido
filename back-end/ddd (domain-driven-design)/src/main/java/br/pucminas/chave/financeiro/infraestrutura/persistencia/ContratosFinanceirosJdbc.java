package br.pucminas.chave.financeiro.infraestrutura.persistencia;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.financeiro.dominio.AluguelVigente;
import br.pucminas.chave.financeiro.dominio.ContratoFinanceiro;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.financeiro.dominio.StatusContratoFinanceiro;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class ContratosFinanceirosJdbc implements ContratosFinanceiros {

    private final JdbcClient jdbc;

    ContratosFinanceirosJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ContratoFinanceiro> porId(ContratoId id) {
        return jdbc.sql("SELECT * FROM financeiro.contrato_financeiro WHERE contrato_id = ?").param(id.valor())
                .query(this::mapear).optional();
    }

    @Override
    public List<ContratoId> naoAcertados() {
        return jdbc.sql("SELECT contrato_id FROM financeiro.contrato_financeiro WHERE status <> 'ACERTADO'")
                .query((rs, linha) -> new ContratoId(rs.getObject("contrato_id", UUID.class))).list();
    }

    @Override
    public void salvar(ContratoFinanceiro c) {
        BigDecimal multa = c.multaRescisoria() == null ? null : c.multaRescisoria().valor();
        if (c.versao() == 0) {
            jdbc.sql("""
                            INSERT INTO financeiro.contrato_financeiro (contrato_id, proprietario_id, inquilino_id,
                                   inicio, fim, dia_vencimento, multa_pct, juros_mes_pct, taxa_adm_pct, devolucao,
                                   multa_rescisoria, status, versao)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)""")
                    .params(c.contratoId().valor(), c.proprietario().valor(), c.inquilino().valor(), c.inicio(),
                            c.fim(), c.diaVencimento(), c.multaPct(), c.jurosMesPct(), c.taxaAdministracaoPct(),
                            c.devolucao(), multa, c.status().name())
                    .update();
        } else {
            int linhas = jdbc.sql("""
                            UPDATE financeiro.contrato_financeiro SET devolucao = ?, multa_rescisoria = ?, status = ?,
                                   versao = versao + 1
                             WHERE contrato_id = ? AND versao = ?""")
                    .params(c.devolucao(), multa, c.status().name(), c.contratoId().valor(), c.versao())
                    .update();
            if (linhas == 0) throw new OptimisticLockingFailureException("Contrato " + c.contratoId() + " mudou");
        }
        c.alugueis().forEach(aluguel -> jdbc.sql("""
                        INSERT INTO financeiro.aluguel_vigente (contrato_id, desde, valor) VALUES (?, ?, ?)
                        ON CONFLICT DO NOTHING""")
                .params(c.contratoId().valor(), aluguel.desde(), aluguel.valor().valor())
                .update());
    }

    private ContratoFinanceiro mapear(ResultSet rs, int linha) throws SQLException {
        ContratoId id = new ContratoId(rs.getObject("contrato_id", UUID.class));
        Date devolucao = rs.getDate("devolucao");
        BigDecimal multa = rs.getBigDecimal("multa_rescisoria");
        return ContratoFinanceiro.reconstituir(id,
                new PessoaId(rs.getObject("proprietario_id", UUID.class)),
                new PessoaId(rs.getObject("inquilino_id", UUID.class)),
                rs.getDate("inicio").toLocalDate(),
                rs.getDate("fim").toLocalDate(),
                rs.getInt("dia_vencimento"),
                rs.getBigDecimal("multa_pct"),
                rs.getBigDecimal("juros_mes_pct"),
                rs.getBigDecimal("taxa_adm_pct"),
                alugueis(id),
                devolucao == null ? null : devolucao.toLocalDate(),
                multa == null ? null : Dinheiro.de(multa),
                StatusContratoFinanceiro.valueOf(rs.getString("status")),
                rs.getLong("versao"));
    }

    private List<AluguelVigente> alugueis(ContratoId id) {
        return jdbc.sql("SELECT desde, valor FROM financeiro.aluguel_vigente WHERE contrato_id = ? ORDER BY desde")
                .param(id.valor())
                .query((rs, linha) -> new AluguelVigente(rs.getDate("desde").toLocalDate(),
                        Dinheiro.de(rs.getBigDecimal("valor"))))
                .list();
    }
}
