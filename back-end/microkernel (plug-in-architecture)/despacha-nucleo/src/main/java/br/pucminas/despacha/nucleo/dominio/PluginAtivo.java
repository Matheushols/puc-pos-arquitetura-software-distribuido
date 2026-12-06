package br.pucminas.despacha.nucleo.dominio;

import java.time.Instant;
import java.util.Map;

/** A plugin switched on (or off) for one store, with that store's configuration. */
public record PluginAtivo(Long id, long lojaId, String pluginId, boolean ativo, Map<String, String> configuracao,
                          Instant ativadoEm) {

    public PluginAtivo {
        configuracao = Map.copyOf(configuracao);
    }

    public PluginAtivo desativado() {
        return new PluginAtivo(id, lojaId, pluginId, false, configuracao, ativadoEm);
    }
}
