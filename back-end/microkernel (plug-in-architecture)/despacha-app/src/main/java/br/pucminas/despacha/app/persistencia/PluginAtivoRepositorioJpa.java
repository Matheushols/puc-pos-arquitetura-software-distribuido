package br.pucminas.despacha.app.persistencia;

import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.dominio.PluginAtivoRepositorio;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** The configuration is opaque to the core: stored as a JSON object of strings and handed back as is. */
@Repository
class PluginAtivoRepositorioJpa implements PluginAtivoRepositorio {

    private static final TypeReference<Map<String, String>> MAPA = new TypeReference<>() {
    };

    private final PluginAtivoJpa ativos;
    private final ObjectMapper json;

    PluginAtivoRepositorioJpa(PluginAtivoJpa ativos, ObjectMapper json) {
        this.ativos = ativos;
        this.json = json;
    }

    @Override
    @Transactional
    public PluginAtivo salvar(PluginAtivo pluginAtivo) {
        PluginAtivoEntity entidade = pluginAtivo.id() == null
                ? new PluginAtivoEntity()
                : ativos.findById(pluginAtivo.id()).orElseGet(PluginAtivoEntity::new);
        entidade.lojaId = pluginAtivo.lojaId();
        entidade.pluginId = pluginAtivo.pluginId();
        entidade.ativo = pluginAtivo.ativo();
        entidade.configuracaoJson = paraJson(pluginAtivo.configuracao());
        entidade.ativadoEm = pluginAtivo.ativadoEm();
        return paraDominio(ativos.save(entidade));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PluginAtivo> buscar(long lojaId, String pluginId) {
        return ativos.findByLojaIdAndPluginId(lojaId, pluginId).map(this::paraDominio);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PluginAtivo> ativosDaLoja(long lojaId) {
        return ativos.findByLojaIdAndAtivoTrueOrderById(lojaId).stream().map(this::paraDominio).toList();
    }

    private PluginAtivo paraDominio(PluginAtivoEntity entidade) {
        return new PluginAtivo(entidade.id, entidade.lojaId, entidade.pluginId, entidade.ativo,
                deJson(entidade.configuracaoJson), entidade.ativadoEm);
    }

    private String paraJson(Map<String, String> configuracao) {
        try {
            return json.writeValueAsString(new TreeMap<>(configuracao));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Configuração de plugin não serializável", e);
        }
    }

    private Map<String, String> deJson(String texto) {
        try {
            return json.readValue(texto, MAPA);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Configuração de plugin corrompida no banco", e);
        }
    }
}
