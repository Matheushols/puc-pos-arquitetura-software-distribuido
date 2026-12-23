package br.coop.sol.compensacao.interno;

import br.coop.sol.compensacao.Demonstrativo;
import br.coop.sol.compensacao.ResumoDoFechamento;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDeDemonstrativos {

    private final JdbcClient jdbc;

    RepositorioDeDemonstrativos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * ADR-SOL-02: one INSERT ... SELECT per plant. The value per kWh is calculated once, and a participant that the
     * distributor did not report becomes a pending statement (UC06, 1a).
     */
    public void calcular(UUID usinaId, YearMonth mes) {
        jdbc.sql("""
                        INSERT INTO compensacao.demonstrativo
                            (numero_uc, mes, usina_id, status, compensado_kwh, valor_por_kwh, economia, assinatura)
                        SELECT p.numero_uc, v.mes, v.usina_id,
                               CASE WHEN c.numero_uc IS NULL THEN 'PENDENTE' ELSE 'CALCULADO' END,
                               c.compensado_kwh,
                               CASE WHEN c.numero_uc IS NOT NULL THEN v.valor_por_kwh END,
                               compensacao.economia(c.compensado_kwh, v.valor_por_kwh),
                               compensacao.assinatura(
                                       compensacao.economia(c.compensado_kwh, v.valor_por_kwh), v.desconto)
                        FROM (SELECT u.id AS usina_id, m.mes,
                                     compensacao.valor_por_kwh(u.distribuidora, u.conexao, m.mes) AS valor_por_kwh,
                                     compensacao.desconto_em(m.mes)                              AS desconto
                              FROM compensacao.usina u, (SELECT ?::char(7) AS mes) m
                              WHERE u.id = ?
                              OFFSET 0) v
                                 CROSS JOIN LATERAL compensacao.participantes_em(v.usina_id, v.mes) p
                                 LEFT JOIN compensacao.compensacao c
                                           ON c.numero_uc = p.numero_uc AND c.mes = v.mes""")
                .params(mes.toString(), usinaId).update();
    }

    /** Whoever had nothing compensated has nothing to pay. */
    public List<GatewayDePagamento.Pedido> aCobrar(String distribuidora, YearMonth mes) {
        return jdbc.sql("""
                        SELECT d.numero_uc, d.assinatura AS valor
                        FROM compensacao.demonstrativo d JOIN compensacao.usina u ON u.id = d.usina_id
                        WHERE u.distribuidora = ? AND d.mes = ? AND d.assinatura > 0 ORDER BY d.numero_uc""")
                .params(distribuidora, mes.toString()).query(GatewayDePagamento.Pedido.class).list();
    }

    public Optional<ResumoDoFechamento> resumo(String distribuidora, YearMonth mes) {
        return jdbc.sql("""
                        SELECT r.status, count(d.*) AS demonstrativos,
                               count(*) FILTER (WHERE d.status = 'PENDENTE') AS pendentes,
                               coalesce(sum(d.economia), 0) AS economia, coalesce(sum(d.assinatura), 0) AS assinatura
                        FROM compensacao.relatorio r
                                 JOIN compensacao.usina u ON u.distribuidora = r.distribuidora
                                 LEFT JOIN compensacao.demonstrativo d ON d.usina_id = u.id AND d.mes = r.mes
                        WHERE r.distribuidora = ? AND r.mes = ?
                        GROUP BY r.status""")
                .params(distribuidora, mes.toString())
                .query((linha, numero) -> new ResumoDoFechamento(distribuidora, mes,
                        ResumoDoFechamento.Situacao.valueOf(linha.getString("status")),
                        linha.getInt("demonstrativos"), linha.getInt("pendentes"),
                        linha.getBigDecimal("economia"), linha.getBigDecimal("assinatura")))
                .optional();
    }

    public Optional<Demonstrativo> buscar(String numeroUc, YearMonth mes) {
        return jdbc.sql("""
                        SELECT d.*, c.status AS cobranca, c.id_externo, c.pix
                        FROM compensacao.demonstrativo d
                                 LEFT JOIN compensacao.cobranca c ON c.numero_uc = d.numero_uc AND c.mes = d.mes
                        WHERE d.numero_uc = ? AND d.mes = ?""")
                .params(numeroUc, mes.toString()).query((linha, numero) -> demonstrativo(linha)).optional();
    }

    private static Demonstrativo demonstrativo(ResultSet linha) throws SQLException {
        BigDecimal economia = linha.getBigDecimal("economia");
        BigDecimal assinatura = linha.getBigDecimal("assinatura");
        String cobranca = linha.getString("cobranca");
        return new Demonstrativo(linha.getString("numero_uc"), YearMonth.parse(linha.getString("mes")),
                Demonstrativo.Situacao.valueOf(linha.getString("status")), linha.getBigDecimal("compensado_kwh"),
                linha.getBigDecimal("valor_por_kwh"), economia, assinatura,
                economia == null ? null : economia.subtract(assinatura),
                cobranca == null ? null
                        : new Demonstrativo.Cobranca(cobranca, linha.getString("id_externo"), linha.getString("pix")));
    }
}
