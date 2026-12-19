package br.pucminas.garagem.vendedores.persistencia;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import br.pucminas.garagem.plataforma.cifra.Cifrador;

/** Fictitious sellers. A Java migration because the phones are encrypted with the key of the environment. */
@Component
class V2__vendedores_do_exemplo extends BaseJavaMigration {

    private static final String PREFIXO_DO_VENDEDOR = "00000000-0000-4000-8000-000000000";
    /** Same ids as the users of the Keycloak realm. */
    private static final String PREFIXO_DO_USUARIO = "10000000-0000-4000-8000-000000000";

    private final Cifrador cifrador;

    V2__vendedores_do_exemplo(Cifrador cifrador) {
        this.cifrador = cifrador;
    }

    @Override
    public void migrate(Context contexto) throws Exception {
        for (String[] colunas : ler()) {
            inserir(contexto.getConnection(), colunas);
        }
    }

    private static List<String[]> ler() throws IOException {
        try (BufferedReader leitor = new BufferedReader(new InputStreamReader(V2__vendedores_do_exemplo.class
                .getResourceAsStream("/exemplo/vendedores.csv"), StandardCharsets.UTF_8))) {
            return leitor.lines().filter(linha -> !linha.isBlank() && !linha.startsWith("#"))
                    .map(linha -> linha.split(";")).toList();
        }
    }

    private void inserir(Connection conexao, String[] c) throws SQLException {
        UUID id = UUID.fromString(PREFIXO_DO_VENDEDOR + c[0]);
        executar(conexao, """
                INSERT INTO vendedor (id, tipo, nome, telefone_cifrado, cidade, usuario_keycloak)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, c[1], c[2], cifrador.cifrar(c[3]), c[4], UUID.fromString(PREFIXO_DO_USUARIO + c[0]));
        avaliar(conexao, id, 5, Integer.parseInt(c[5]));
        avaliar(conexao, id, 4, Integer.parseInt(c[6]));
    }

    private static void avaliar(Connection conexao, UUID vendedor, int nota, int quantas) throws SQLException {
        executar(conexao, "INSERT INTO avaliacao (vendedor_id, nota) SELECT ?, ? FROM generate_series(1, ?)",
                vendedor, nota, quantas);
    }

    private static void executar(Connection conexao, String sql, Object... valores) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) {
                comando.setObject(i + 1, valores[i]);
            }
            comando.executeUpdate();
        }
    }
}
