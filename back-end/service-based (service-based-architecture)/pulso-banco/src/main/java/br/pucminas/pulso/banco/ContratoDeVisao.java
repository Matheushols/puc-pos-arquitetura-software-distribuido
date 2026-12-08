package br.pucminas.pulso.banco;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Section 18.1: a published view is a contract. The owner's test lists the columns and types it promised,
 * and this check reports any that disappeared or changed type. Extra columns are allowed (section 9.4).
 */
public final class ContratoDeVisao {

    private ContratoDeVisao() {
    }

    /** Problems found in the view, empty when it honours the contract. */
    public static List<String> violacoes(DataSource banco, String esquema, String visao, Map<String, String> colunas) {
        Map<String, String> atuais = colunasAtuais(banco, esquema, visao);
        List<String> violacoes = new ArrayList<>();
        if (atuais.isEmpty()) {
            violacoes.add("%s.%s não existe".formatted(esquema, visao));
            return violacoes;
        }
        colunas.forEach((coluna, tipo) -> {
            String atual = atuais.get(coluna);
            if (atual == null) {
                violacoes.add("%s.%s: coluna %s ausente".formatted(esquema, visao, coluna));
            } else if (!atual.equals(tipo)) {
                violacoes.add("%s.%s: coluna %s mudou de %s para %s".formatted(esquema, visao, coluna, tipo, atual));
            }
        });
        return violacoes;
    }

    private static Map<String, String> colunasAtuais(DataSource banco, String esquema, String visao) {
        String sql = """
                select column_name, data_type from information_schema.columns
                where table_schema = ? and table_name = ? order by ordinal_position
                """;
        Map<String, String> colunas = new LinkedHashMap<>();
        try (Connection conexao = banco.getConnection(); PreparedStatement consulta = conexao.prepareStatement(sql)) {
            consulta.setString(1, esquema);
            consulta.setString(2, visao);
            try (ResultSet linhas = consulta.executeQuery()) {
                while (linhas.next()) {
                    colunas.put(linhas.getString(1), linhas.getString(2));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao ler as colunas de " + esquema + "." + visao, e);
        }
        return colunas;
    }
}
