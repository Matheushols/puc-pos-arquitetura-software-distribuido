package br.pucminas.despacha.app.api.dto;

import java.time.Instant;
import java.util.Map;

public record PluginAtivoResponse(String pluginId, String transportadora, boolean ativo,
                                  Map<String, String> configuracao, Instant ativadoEm) {
}
