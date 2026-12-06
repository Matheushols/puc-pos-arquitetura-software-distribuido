package br.pucminas.despacha.app.api;

import br.pucminas.despacha.app.PluginComSegredo;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.plugins.Disjuntor;
import br.pucminas.despacha.nucleo.plugins.PluginCarregado;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RespostasTest {

    @Test
    void campoSecretoNuncaVoltaNaResposta() { // section 17
        PluginComSegredo plugin = new PluginComSegredo();
        PluginCarregado carregado = new PluginCarregado(plugin, plugin.descrever(),
                new Disjuntor(5, Duration.ofSeconds(60), Clock.systemUTC()));
        PluginAtivo ativo = new PluginAtivo(1L, 1, "com-segredo", true, Map.of("conta", "42", "token", "tok-123"),
                Instant.EPOCH);

        assertThat(Respostas.pluginAtivo(ativo, carregado).configuracao())
                .containsEntry("conta", "42")
                .containsEntry("token", "********");
    }
}
