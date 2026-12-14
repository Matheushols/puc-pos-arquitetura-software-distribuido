package br.pucminas.chave;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AplicacaoSobeIT extends TesteDeIntegracao {

    @Autowired
    private JdbcClient jdbc;

    /** pg_tables lists every table; information_schema hides the ones the application user cannot read. */
    @Test
    void cadaModuloTemSeuEsquemaComSuasMigracoes() {
        List<String> esquemas = jdbc.sql("""
                        SELECT schemaname FROM pg_catalog.pg_tables
                         WHERE tablename = 'flyway_schema_history' ORDER BY 1""")
                .query(String.class).list();

        assertThat(esquemas).containsExactly("anuncios", "financeiro", "locacao", "modulith", "vistorias");
    }
}
