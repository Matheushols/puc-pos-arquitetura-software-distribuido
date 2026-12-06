package br.pucminas.despacha.app;

import br.pucminas.despacha.nucleo.plugins.PluginCarregado;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class DespachaApplicationTest {

    @Autowired
    RegistroPlugins registro;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void sobeComOsPluginsDoClasspathEspelhadosNoBanco() {
        assertThat(registro.instalados()).extracting(PluginCarregado::id)
                .contains("jato-expresso", "ponto-retira", "rota-postal");
        assertThat(jdbc.queryForList("select id from plugin_instalado order by id", String.class))
                .containsExactlyElementsOf(registro.instalados().stream().map(PluginCarregado::id).toList());
    }
}
