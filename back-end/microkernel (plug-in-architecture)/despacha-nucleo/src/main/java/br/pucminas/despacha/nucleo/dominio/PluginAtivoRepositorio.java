package br.pucminas.despacha.nucleo.dominio;

import java.util.List;
import java.util.Optional;

public interface PluginAtivoRepositorio {

    PluginAtivo salvar(PluginAtivo pluginAtivo);

    Optional<PluginAtivo> buscar(long lojaId, String pluginId);

    /** Only the rows with {@code ativo = true}. */
    List<PluginAtivo> ativosDaLoja(long lojaId);
}
