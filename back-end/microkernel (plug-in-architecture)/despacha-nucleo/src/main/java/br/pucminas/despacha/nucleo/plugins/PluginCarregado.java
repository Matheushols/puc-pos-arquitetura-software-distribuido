package br.pucminas.despacha.nucleo.plugins;

import br.pucminas.despacha.spi.DescricaoPlugin;
import br.pucminas.despacha.spi.PluginTransportadora;

/** An installed plugin: the implementation, what it said about itself at startup and its circuit breaker. */
public record PluginCarregado(PluginTransportadora plugin, DescricaoPlugin descricao, Disjuntor disjuntor) {

    public String id() {
        return descricao.id();
    }

    public String nome() {
        return descricao.nome();
    }
}
