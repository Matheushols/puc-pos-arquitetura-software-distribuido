package br.coop.sol.poc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** The rule written in the most obvious way, to compare with. Half up, as the rule asks. */
record Referencia(BigDecimal economia, BigDecimal assinatura) {

    static Referencia de(BigDecimal compensado, BigDecimal valorPorKwh, BigDecimal desconto) {
        BigDecimal economia = compensado.multiply(valorPorKwh).setScale(2, RoundingMode.HALF_UP);
        BigDecimal pago = BigDecimal.ONE.subtract(desconto.movePointLeft(2));
        return new Referencia(economia, economia.multiply(pago).setScale(2, RoundingMode.HALF_UP));
    }

    /** The tariffs of April 2027 are written here again on purpose: the query that finds them is also under test. */
    static int divergentes(Connection banco, int casos) throws SQLException {
        int divergentes = 0;
        try (PreparedStatement consulta = banco.prepareStatement("""
                SELECT c.usina, c.compensado_kwh, d.economia, d.assinatura
                FROM cota c LEFT JOIN demonstrativo d ON d.uc = c.uc ORDER BY c.uc LIMIT ?""")) {
            consulta.setInt(1, casos);
            ResultSet linhas = consulta.executeQuery();
            while (linhas.next()) {
                Referencia esperado = de(linhas.getBigDecimal("compensado_kwh"),
                        new BigDecimal(linhas.getInt("usina") == 1 ? "0.727500" : "0.870000"), new BigDecimal("15"));
                boolean igual = esperado.equals(
                        new Referencia(linhas.getBigDecimal("economia"), linhas.getBigDecimal("assinatura")));
                divergentes += igual ? 0 : 1;
            }
        }
        return divergentes;
    }
}
