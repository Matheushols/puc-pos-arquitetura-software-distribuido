package br.coop.sol.compensacao.interno;

import br.coop.sol.compensacao.regras.RelatorioDeCompensacao;
import br.coop.sol.compensacao.regras.RelatorioDeCompensacao.Linha;
import br.coop.sol.geracao.FechamentoMensalDaUsina;
import br.coop.sol.rateio.Cota;
import br.coop.sol.rateio.ListaDeRateio;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Repository
public class RepositorioDeCompensacao {

    private static final int UNIDADES_NA_MENSAGEM = 5;
    /** RN05: how long a credit is kept, in months. */
    private static final int VALIDADE_DO_CREDITO = 60;

    private final JdbcClient jdbc;
    private final JdbcTemplate emLote;

    RepositorioDeCompensacao(JdbcClient jdbc, JdbcTemplate emLote) {
        this.jdbc = jdbc;
        this.emLote = emLote;
    }

    // ---------- copies of what other modules publish ----------

    void copiarLista(ListaDeRateio lista, LocalDate conexao) {
        jdbc.sql("""
                        INSERT INTO compensacao.usina (id, distribuidora, conexao) VALUES (?, ?, ?)
                        ON CONFLICT (id) DO NOTHING""")
                .params(lista.usinaId(), lista.distribuidora(), conexao).update();
        List<Cota> cotas = lista.cotas();
        emLote.update(conexaoJdbc -> {
            var comando = conexaoJdbc.prepareStatement("""
                    INSERT INTO compensacao.participante (usina_id, ciclo, numero_uc, percentual)
                    SELECT ?, ?, nova.numero_uc, nova.percentual
                    FROM unnest(?, ?) AS nova (numero_uc, percentual)
                    ON CONFLICT DO NOTHING""");
            comando.setObject(1, lista.usinaId());
            comando.setString(2, lista.ciclo().toString());
            comando.setArray(3, conexaoJdbc.createArrayOf("varchar", coluna(cotas, Cota::numeroUc)));
            comando.setArray(4, conexaoJdbc.createArrayOf("numeric", coluna(cotas, Cota::percentual)));
            return comando;
        });
    }

    void copiarGeracao(FechamentoMensalDaUsina fechamento) {
        jdbc.sql("""
                        INSERT INTO compensacao.geracao_da_usina (usina_id, mes, injetada_kwh) VALUES (?, ?, ?)
                        ON CONFLICT DO NOTHING""")
                .params(fechamento.usinaId(), fechamento.mes().toString(), fechamento.injetadaKwh()).update();
    }

    // ---------- the report ----------

    public void travar(String distribuidora, YearMonth mes) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(?, 1))").param(distribuidora + "|" + mes)
                .query((linha, numero) -> true).single();
    }

    public boolean aprovado(String distribuidora, YearMonth mes) {
        return jdbc.sql("""
                        SELECT count(*) FROM compensacao.relatorio
                        WHERE distribuidora = ? AND mes = ? AND status = 'APROVADO'""")
                .params(distribuidora, mes.toString()).query(Integer.class).single() > 0;
    }

    public List<UUID> usinasComParticipantes(String distribuidora, YearMonth mes) {
        return jdbc.sql("""
                        SELECT u.id FROM compensacao.usina u
                        WHERE u.distribuidora = ?
                          AND EXISTS (SELECT 1 FROM compensacao.participantes_em(u.id, ?)) ORDER BY u.id""")
                .params(distribuidora, mes.toString()).query(UUID.class).list();
    }

    /** Writes the lines of the report over those of a previous import of the same month. */
    public void substituir(RelatorioDeCompensacao relatorio, List<UUID> usinas) {
        String mes = relatorio.mes().toString();
        jdbc.sql("DELETE FROM compensacao.demonstrativo WHERE mes = ? AND usina_id = ANY (?)")
                .params(mes, usinas.toArray(UUID[]::new)).update();
        jdbc.sql("""
                        DELETE FROM compensacao.compensacao WHERE mes = ? AND numero_uc IN (
                            SELECT p.numero_uc FROM unnest(?) usina, compensacao.participantes_em(usina, ?) p)""")
                .params(mes, usinas.toArray(UUID[]::new), mes).update();
        List<Linha> linhas = relatorio.linhas();
        emLote.update(conexao -> {
            var comando = conexao.prepareStatement("""
                    INSERT INTO compensacao.compensacao (numero_uc, mes, compensado_kwh, saldo_kwh)
                    SELECT nova.numero_uc, ?, nova.compensado, nova.saldo
                    FROM unnest(?, ?, ?) AS nova (numero_uc, compensado, saldo)
                    ON CONFLICT DO NOTHING""");
            comando.setString(1, mes);
            comando.setArray(2, conexao.createArrayOf("varchar", coluna(linhas, Linha::numeroUc)));
            comando.setArray(3, conexao.createArrayOf("numeric", coluna(linhas, Linha::compensadoKwh)));
            comando.setArray(4, conexao.createArrayOf("numeric", coluna(linhas, Linha::saldoKwh)));
            return comando;
        });
    }

    public boolean geracaoEmAberto(List<UUID> usinas, YearMonth mes) {
        return jdbc.sql("SELECT count(*) FROM compensacao.geracao_da_usina WHERE mes = ? AND usina_id = ANY (?)")
                .params(mes.toString(), usinas.toArray(UUID[]::new)).query(Integer.class).single() < usinas.size();
    }

    public List<String> unidadesDesconhecidas(RelatorioDeCompensacao relatorio, List<UUID> usinas) {
        return jdbc.sql("""
                        SELECT numero_uc FROM unnest(?) AS numero_uc
                        EXCEPT
                        SELECT p.numero_uc FROM unnest(?) usina, compensacao.participantes_em(usina, ?) p
                        ORDER BY 1 LIMIT ?""")
                .params(relatorio.linhas().stream().map(Linha::numeroUc).toArray(String[]::new),
                        usinas.toArray(UUID[]::new), relatorio.mes().toString(), UNIDADES_NA_MENSAGEM)
                .query(String.class).list();
    }

    /**
     * RN05: what was compensated plus what is left cannot pass the credits of the month plus the previous balance.
     * One hundredth of kWh of tolerance, for the rounding of the distributor.
     */
    public List<String> unidadesComCreditoDemais(List<UUID> usinas, YearMonth mes) {
        return jdbc.sql("""
                        SELECT c.numero_uc
                        FROM compensacao.geracao_da_usina g
                                 CROSS JOIN LATERAL compensacao.participantes_em(g.usina_id, g.mes) p
                                 JOIN compensacao.compensacao c ON c.numero_uc = p.numero_uc AND c.mes = g.mes
                                 LEFT JOIN LATERAL (SELECT a.saldo_kwh FROM compensacao.compensacao a
                                                    WHERE a.numero_uc = c.numero_uc AND a.mes < c.mes AND a.mes >= ?
                                                    ORDER BY a.mes DESC LIMIT 1) anterior ON TRUE
                        WHERE g.mes = ? AND g.usina_id = ANY (?)
                          AND c.compensado_kwh + c.saldo_kwh
                            > round(g.injetada_kwh * p.percentual / 100, 2) + coalesce(anterior.saldo_kwh, 0) + 0.01
                        ORDER BY 1 LIMIT ?""")
                .params(mes.minusMonths(VALIDADE_DO_CREDITO).toString(), mes.toString(),
                        usinas.toArray(UUID[]::new), UNIDADES_NA_MENSAGEM)
                .query(String.class).list();
    }

    public boolean temTarifaETransicao(List<UUID> usinas, YearMonth mes) {
        return jdbc.sql("""
                        SELECT bool_and(compensacao.valor_por_kwh(u.distribuidora, u.conexao, ?) IS NOT NULL
                                            AND compensacao.desconto_em(?) IS NOT NULL)
                        FROM compensacao.usina u WHERE u.id = ANY (?)""")
                .params(mes.toString(), mes.toString(), usinas.toArray(UUID[]::new)).query(Boolean.class).single();
    }

    public void registrarImportacao(String distribuidora, YearMonth mes, String hash, Instant agora) {
        jdbc.sql("""
                        INSERT INTO compensacao.relatorio (distribuidora, mes, arquivo_hash, status, importado_em)
                        VALUES (?, ?, ?, 'IMPORTADO', ?)
                        ON CONFLICT (distribuidora, mes) DO UPDATE
                            SET arquivo_hash = EXCLUDED.arquivo_hash, importado_em = EXCLUDED.importado_em""")
                .params(distribuidora, mes.toString(), hash, Timestamp.from(agora)).update();
    }

    public void registrarAprovacao(String distribuidora, YearMonth mes, Instant agora) {
        jdbc.sql("""
                        UPDATE compensacao.relatorio SET status = 'APROVADO', aprovado_em = ?
                        WHERE distribuidora = ? AND mes = ?""")
                .params(Timestamp.from(agora), distribuidora, mes.toString()).update();
    }

    private static <T> Object[] coluna(List<T> linhas, Function<T, ?> campo) {
        return linhas.stream().map(campo).toArray();
    }
}
