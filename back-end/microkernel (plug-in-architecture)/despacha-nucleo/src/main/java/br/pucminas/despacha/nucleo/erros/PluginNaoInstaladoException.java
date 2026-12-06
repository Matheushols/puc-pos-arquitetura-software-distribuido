package br.pucminas.despacha.nucleo.erros;

/** No installed plugin has the given id (404). */
public class PluginNaoInstaladoException extends RuntimeException {

    public PluginNaoInstaladoException(String mensagem) {
        super(mensagem);
    }
}
