package br.pucminas.despacha.nucleo.plugins;

import br.pucminas.despacha.nucleo.dominio.PluginAtivoRepositorio;
import br.pucminas.despacha.nucleo.erros.PluginNaoInstaladoException;
import br.pucminas.despacha.spi.Contrato;
import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.PluginTransportadora;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * The microkernel's registry: built once at startup from the plugins found on the classpath,
 * plus the per-store table of active plugins and their configuration.
 */
public class RegistroPlugins {

    private static final Logger LOG = System.getLogger(RegistroPlugins.class.getName());

    private final Map<String, PluginCarregado> plugins;
    private final PluginAtivoRepositorio ativos;

    public RegistroPlugins(Iterable<PluginTransportadora> encontrados, int versaoMaiorAceita,
                           Supplier<Disjuntor> fabricaDeDisjuntores, PluginAtivoRepositorio ativos) {
        this.ativos = ativos;
        Map<String, PluginCarregado> carregados = new TreeMap<>();
        for (PluginTransportadora plugin : encontrados) {
            descrever(plugin)
                    .filter(descricao -> compativel(descricao, versaoMaiorAceita))
                    .ifPresent(descricao -> registrar(carregados,
                            new PluginCarregado(plugin, descricao, fabricaDeDisjuntores.get())));
        }
        this.plugins = Collections.unmodifiableMap(carregados);
    }

    /** Every implementation of the contract declared in a {@code META-INF/services} file visible to the loader. */
    public static List<PluginTransportadora> descobrir(ClassLoader carregador) {
        List<PluginTransportadora> encontrados = new ArrayList<>();
        for (ServiceLoader.Provider<PluginTransportadora> provedor :
                ServiceLoader.load(PluginTransportadora.class, carregador).stream().toList()) {
            try {
                encontrados.add(provedor.get());
            } catch (ServiceConfigurationError erro) {
                LOG.log(Level.ERROR, "Plugin ignorado: não foi possível instanciar " + provedor.type().getName(), erro);
            }
        }
        return encontrados;
    }

    public List<PluginCarregado> instalados() {
        return List.copyOf(plugins.values());
    }

    public Optional<PluginCarregado> buscar(String pluginId) {
        return Optional.ofNullable(plugins.get(pluginId));
    }

    public PluginCarregado exigir(String pluginId) {
        return buscar(pluginId).orElseThrow(() -> new PluginNaoInstaladoException(
                "Nenhum plugin instalado tem o id %s.".formatted(pluginId)));
    }

    /** RN06: the plugins switched on for the store, in activation order. Suspension is checked by the executor. */
    public List<PluginDaLoja> ativosDaLoja(long lojaId) {
        return ativos.ativosDaLoja(lojaId).stream()
                .flatMap(ativo -> buscar(ativo.pluginId())
                        .map(plugin -> new PluginDaLoja(plugin, ativo.configuracao())).stream())
                .toList();
    }

    private static Optional<DescricaoPlugin> descrever(PluginTransportadora plugin) {
        try {
            return Optional.of(plugin.descrever());
        } catch (RuntimeException erro) {
            LOG.log(Level.ERROR, "Plugin ignorado: " + plugin.getClass().getName() + " falhou ao se descrever", erro);
            return Optional.empty();
        }
    }

    /** RN18: only plugins written for the same major version of the contract are loaded. */
    private static boolean compativel(DescricaoPlugin descricao, int versaoMaiorAceita) {
        boolean compativel = Contrato.versaoMaior(descricao.versaoContrato()) == versaoMaiorAceita;
        if (!compativel) {
            LOG.log(Level.WARNING, "Plugin {0} ignorado: implementa o contrato {1} e o núcleo aceita {2}.x",
                    descricao.id(), descricao.versaoContrato(), versaoMaiorAceita);
        }
        return compativel;
    }

    /** RN20: two plugins with the same id stop the application; better than quoting with the wrong one. */
    private static void registrar(Map<String, PluginCarregado> carregados, PluginCarregado plugin) {
        PluginCarregado anterior = carregados.putIfAbsent(plugin.id(), plugin);
        if (anterior != null) {
            throw new IllegalStateException("Dois plugins com o id %s: %s e %s".formatted(plugin.id(),
                    anterior.plugin().getClass().getName(), plugin.plugin().getClass().getName()));
        }
        LOG.log(Level.INFO, "Plugin {0} {1} carregado (contrato {2})", plugin.id(), plugin.descricao().versao(),
                plugin.descricao().versaoContrato());
    }
}
