package br.pucminas.despacha.nucleo.dominio;

/** Outcome and time of one plugin in one quote (observability, section 6.2). */
public record ResultadoPlugin(String pluginId, StatusResultado status, String motivo, long duracaoMs) {
}
