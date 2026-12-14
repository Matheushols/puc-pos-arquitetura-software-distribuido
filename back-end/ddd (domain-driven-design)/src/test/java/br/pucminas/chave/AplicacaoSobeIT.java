package br.pucminas.chave;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AplicacaoSobeIT extends TesteDeIntegracao {

    @Autowired
    private JdbcClient jdbc;

    @Test
    void cadaModuloTemSeuEsquemaComSuasMigracoes() {
        List<String> esquemas = jdbc.sql("""
                        SELECT DISTINCT table_schema FROM information_schema.tables
                         WHERE table_name = 'flyway_schema_history' ORDER BY 1""")
                .query(String.class).list();

        assertThat(esquemas).containsAll(List.of("anuncios", "modulith"));
    }
}
