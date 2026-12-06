package br.pucminas.lastro;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

/** Test classes share the cached Spring context, and so the database: each test starts empty. */
public final class BancoDeTeste {

    private static final List<String> TABELAS = List.of("sugestao", "lancamento", "item_quarentena",
            "metrica_filtro", "importacao", "titulo", "nome_no_extrato", "contato", "regra_categorizacao",
            "conta_bancaria");

    private BancoDeTeste() {
    }

    public static void limpar(JdbcTemplate jdbc) {
        TABELAS.forEach(tabela -> jdbc.execute("DELETE FROM " + tabela));
    }
}
