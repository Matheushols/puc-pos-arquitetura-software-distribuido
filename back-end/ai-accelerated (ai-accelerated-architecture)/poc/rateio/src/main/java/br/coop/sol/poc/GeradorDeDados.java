package br.coop.sol.poc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

/** Fictitious subscribers in two plants. The same seed gives the same data to both versions. */
final class GeradorDeDados {

    private static final String ESQUEMA = """
            DROP TABLE IF EXISTS demonstrativo, cota, tarifa;
            CREATE TABLE tarifa (usina INT, vigente_desde DATE, valor_por_kwh NUMERIC(10, 6), desconto NUMERIC(5, 2),
                                 PRIMARY KEY (usina, vigente_desde));
            CREATE TABLE cota (uc INT PRIMARY KEY, usina INT NOT NULL, compensado_kwh NUMERIC(12, 3) NOT NULL);
            CREATE TABLE demonstrativo (uc INT PRIMARY KEY, economia NUMERIC(12, 2), assinatura NUMERIC(12, 2));
            INSERT INTO tarifa VALUES (1, '2026-01-01', 0.700000, 15), (1, '2027-01-01', 0.727500, 15),
                                      (2, '2026-01-01', 0.830000, 15), (2, '2027-01-01', 0.870000, 15);
            SELECT setseed(0.42);""";

    private GeradorDeDados() {
    }

    static void gerar(Connection banco, int assinantes) throws SQLException {
        try (Statement comando = banco.createStatement()) {
            comando.execute(ESQUEMA);
        }
        try (PreparedStatement cotas = banco.prepareStatement("""
                INSERT INTO cota SELECT n, 1 + n % 2, round((30 + random() * 400)::numeric, 3)
                FROM generate_series(1, ?) n""")) {
            cotas.setInt(1, assinantes);
            cotas.executeUpdate();
        }
        try (Statement comando = banco.createStatement()) {
            comando.execute("ANALYZE");
        }
    }
}
