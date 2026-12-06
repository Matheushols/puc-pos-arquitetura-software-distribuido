package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import br.pucminas.despacha.spi.CampoConfiguracao;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Knows, from each plugin's own schema, which configuration fields are secret: those are encrypted
 * on the way into the database and decrypted on the way back to the core, which hands them to the plugin.
 */
@Component
class ProtecaoDeSegredos {

    private final RegistroPlugins registro;
    private final CifradorDeSegredos cifrador;

    ProtecaoDeSegredos(@Lazy RegistroPlugins registro, CifradorDeSegredos cifrador) {
        this.registro = registro;
        this.cifrador = cifrador;
    }

    Map<String, String> proteger(String pluginId, Map<String, String> configuracao) {
        return transformarSecretos(pluginId, configuracao, valor -> CifradorDeSegredos.cifrado(valor)
                ? valor
                : cifrador.cifrar(valor));
    }

    Map<String, String> revelar(String pluginId, Map<String, String> configuracao) {
        return transformarSecretos(pluginId, configuracao, cifrador::decifrar);
    }

    private Map<String, String> transformarSecretos(String pluginId, Map<String, String> configuracao,
                                                    UnaryOperator<String> transformacao) {
        Set<String> secretos = camposSecretos(pluginId);
        Map<String, String> resultado = new HashMap<>(configuracao);
        resultado.replaceAll((campo, valor) -> secretos.contains(campo) && valor != null ? transformacao.apply(valor) : valor);
        return resultado;
    }

    private Set<String> camposSecretos(String pluginId) {
        return registro.buscar(pluginId)
                .map(plugin -> plugin.descricao().esquemaConfiguracao().stream()
                        .filter(CampoConfiguracao::secreto)
                        .map(CampoConfiguracao::nome)
                        .collect(Collectors.toSet()))
                .orElse(Set.of());
    }
}
