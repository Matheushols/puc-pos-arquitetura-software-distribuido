package br.pucminas.despacha.nucleo.erros;

/** RN19: the plugin itself refused the configuration; its message goes to the merchant (422). */
public class ConfiguracaoDePluginInvalidaException extends RuntimeException {

    public ConfiguracaoDePluginInvalidaException(String mensagemDoPlugin) {
        super(mensagemDoPlugin);
    }
}
