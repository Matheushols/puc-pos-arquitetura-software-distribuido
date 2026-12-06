package br.pucminas.despacha.nucleo.plugins;

import br.pucminas.despacha.nucleo.PluginFalso;
import br.pucminas.despacha.nucleo.RepositoriosEmMemoria;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.erros.PluginNaoInstaladoException;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.PluginTransportadora;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegistroPluginsTest {

    private final RepositoriosEmMemoria repositorios = new RepositoriosEmMemoria();

    @Test
    void descobreOsPluginsDoClasspathPeloServiceLoader() {
        List<PluginTransportadora> encontrados = RegistroPlugins.descobrir(getClass().getClassLoader());

        assertThat(encontrados).hasSize(1).first().isInstanceOf(PluginDoClasspath.class);
    }

    @Test
    void ignoraPluginDeOutraVersaoMaiorDoContrato() { // T22
        RegistroPlugins registro = registro(PluginFalso.com("atual", "Atual"), PluginFalso.comContrato("futuro", "2.0"),
                PluginFalso.comContrato("menor", "1.7"));

        assertThat(registro.instalados()).extracting(PluginCarregado::id).containsExactly("atual", "menor");
    }

    @Test
    void doisPluginsComOMesmoIdImpedemAAplicacaoDeSubir() { // T23
        assertThatThrownBy(() -> registro(PluginFalso.com("rota", "Rota A"), PluginFalso.com("rota", "Rota B")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Dois plugins com o id rota");
    }

    @Test
    void ignoraPluginQueFalhaAoSeDescrever() {
        PluginTransportadora quebrado = new PluginFalso.Quebrado();

        assertThat(registro(quebrado, PluginFalso.com("ok", "Ok")).instalados()).extracting(PluginCarregado::id)
                .containsExactly("ok");
    }

    @Test
    void entregaOsAtivosDaLojaComAConfiguracaoNaOrdemDeAtivacao() {
        RegistroPlugins registro = registro(PluginFalso.com("a", "A"), PluginFalso.com("b", "B"), PluginFalso.com("c", "C"));
        ativar(1, "c", true);
        ativar(1, "a", true);
        ativar(1, "b", false);
        ativar(2, "b", true);
        ativar(1, "removido", true);

        List<PluginDaLoja> ativos = registro.ativosDaLoja(1);

        assertThat(ativos).extracting(ativo -> ativo.plugin().id()).containsExactly("c", "a");
        assertThat(ativos.getFirst().configuracao()).containsEntry("token", "c");
    }

    @Test
    void buscaPorIdEExigeQueEstejaInstalado() {
        RegistroPlugins registro = registro(PluginFalso.com("a", "A"));

        assertThat(registro.exigir("a").descricao()).extracting(DescricaoPlugin::nome).isEqualTo("A");
        assertThatThrownBy(() -> registro.exigir("x")).isInstanceOf(PluginNaoInstaladoException.class);
    }

    private void ativar(long lojaId, String pluginId, boolean ativo) {
        repositorios.ativos.salvar(new PluginAtivo(null, lojaId, pluginId, ativo, Map.of("token", pluginId), Instant.EPOCH));
    }

    private RegistroPlugins registro(PluginTransportadora... plugins) {
        return new RegistroPlugins(List.of(plugins), 1,
                () -> new Disjuntor(5, Duration.ofSeconds(60), Clock.systemUTC()), repositorios.ativos);
    }
}
