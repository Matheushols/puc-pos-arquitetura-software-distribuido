package br.coop.sol.poc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The two versions of section 11.3. */
enum VersaoDoCalculo {

    /** The first draft: a query for the share, another for the tariff and an INSERT, for each subscriber. */
    JAVA_POR_ASSINANTE {
        @Override
        int calcular(Connection banco) throws SQLException {
            int calculados = 0;
            for (int uc : assinantes(banco)) {
                calculados += calcularUm(banco, uc);
            }
            return calculados;
        }
    },

    SQL_EM_LOTE {
        @Override
        int calcular(Connection banco) throws SQLException {
            int calculados = 0;
            for (int usina : new int[]{1, 2}) {
                try (PreparedStatement lote = banco.prepareStatement("""
                        INSERT INTO demonstrativo
                        SELECT e.uc, e.economia, round(e.economia * (100 - e.desconto) / 100, 2)
                        FROM (SELECT c.uc, t.desconto, round(c.compensado_kwh * t.valor_por_kwh, 2) AS economia
                              FROM cota c, (SELECT * FROM tarifa WHERE usina = ? AND vigente_desde <= DATE '2027-04-01'
                                            ORDER BY vigente_desde DESC LIMIT 1) t
                              WHERE c.usina = t.usina) e""")) {
                    lote.setInt(1, usina);
                    calculados += lote.executeUpdate();
                }
            }
            return calculados;
        }
    };

    abstract int calcular(Connection banco) throws SQLException;

    String nome() {
        return name().toLowerCase().replace('_', '-');
    }

    static VersaoDoCalculo doNome(String nome) {
        return Arrays.stream(values()).filter(versao -> versao.nome().equals(nome)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("VERSAO_CALCULO desconhecida: " + nome));
    }

    private static List<Integer> assinantes(Connection banco) throws SQLException {
        List<Integer> ucs = new ArrayList<>();
        try (Statement comando = banco.createStatement(); ResultSet linhas = comando.executeQuery("SELECT uc FROM cota")) {
            while (linhas.next()) {
                ucs.add(linhas.getInt(1));
            }
        }
        return ucs;
    }

    private static int calcularUm(Connection banco, int uc) throws SQLException {
        try (PreparedStatement cota = banco.prepareStatement("SELECT usina, compensado_kwh FROM cota WHERE uc = ?");
             PreparedStatement tarifa = banco.prepareStatement("""
                     SELECT valor_por_kwh, desconto FROM tarifa
                     WHERE usina = ? AND vigente_desde <= DATE '2027-04-01' ORDER BY vigente_desde DESC LIMIT 1""");
             PreparedStatement gravar = banco.prepareStatement("INSERT INTO demonstrativo VALUES (?, ?, ?)")) {
            cota.setInt(1, uc);
            ResultSet daCota = cota.executeQuery();
            daCota.next();
            tarifa.setInt(1, daCota.getInt("usina"));
            ResultSet daTarifa = tarifa.executeQuery();
            daTarifa.next();
            Referencia conta = Referencia.de(daCota.getBigDecimal("compensado_kwh"),
                    daTarifa.getBigDecimal("valor_por_kwh"), daTarifa.getBigDecimal("desconto"));
            gravar.setInt(1, uc);
            gravar.setBigDecimal(2, conta.economia());
            gravar.setBigDecimal(3, conta.assinatura());
            return gravar.executeUpdate();
        }
    }
}
