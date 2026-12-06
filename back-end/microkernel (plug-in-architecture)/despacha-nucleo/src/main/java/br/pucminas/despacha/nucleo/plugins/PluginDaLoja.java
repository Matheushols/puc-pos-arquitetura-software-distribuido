package br.pucminas.despacha.nucleo.plugins;

import java.util.Map;

/** A plugin active for one store, with the configuration it receives on every call. */
public record PluginDaLoja(PluginCarregado plugin, Map<String, String> configuracao) {
}
