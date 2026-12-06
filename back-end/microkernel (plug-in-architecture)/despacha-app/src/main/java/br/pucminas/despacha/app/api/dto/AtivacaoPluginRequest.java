package br.pucminas.despacha.app.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

/** The plugin's own configuration; only the plugin knows what it means (RN19). */
public record AtivacaoPluginRequest(@NotNull Map<String, String> configuracao) {
}
