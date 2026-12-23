package br.coop.sol.geracao.interno;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

@Repository
public class RepositorioDeGeracao {

    private final JdbcClient jdbc;

    RepositorioDeGeracao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** A reading and a closing of the same plant wait for each other. */
    public void travar(UUID usinaId) {
        jdbc.sql("SELECT 1 FROM geracao.usina WHERE id = ? FOR UPDATE").param(usinaId).query(Integer.class).single();
    }

    public void gravar(UUID usinaId, LocalDate dia, BigDecimal injetadaKwh) {
        jdbc.sql("""
                        INSERT INTO geracao.geracao_diaria (usina_id, dia, injetada_kwh) VALUES (?, ?, ?)
                        ON CONFLICT (usina_id, dia) DO UPDATE SET injetada_kwh = EXCLUDED.injetada_kwh""")
                .params(usinaId, dia, injetadaKwh).update();
    }

    public boolean fechada(UUID usinaId, YearMonth mes) {
        return jdbc.sql("SELECT count(*) FROM geracao.geracao_mensal WHERE usina_id = ? AND mes = ?")
                .params(usinaId, mes.toString()).query(Integer.class).single() > 0;
    }

    public int diasLidos(UUID usinaId, YearMonth mes) {
        return jdbc.sql("SELECT count(*) FROM geracao.geracao_diaria WHERE usina_id = ? AND dia BETWEEN ? AND ?")
                .params(usinaId, mes.atDay(1), mes.atEndOfMonth()).query(Integer.class).single();
    }

    public BigDecimal fechar(UUID usinaId, YearMonth mes) {
        return jdbc.sql("""
                        INSERT INTO geracao.geracao_mensal (usina_id, mes, injetada_kwh)
                        SELECT usina_id, ?, sum(injetada_kwh)
                        FROM geracao.geracao_diaria
                        WHERE usina_id = ? AND dia BETWEEN ? AND ?
                        GROUP BY usina_id
                        RETURNING injetada_kwh""")
                .params(mes.toString(), usinaId, mes.atDay(1), mes.atEndOfMonth())
                .query(BigDecimal.class).single();
    }
}
