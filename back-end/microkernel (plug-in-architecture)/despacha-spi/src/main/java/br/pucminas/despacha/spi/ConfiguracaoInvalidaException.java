package br.pucminas.despacha.spi;

/** Thrown by a plugin when a store's configuration is wrong. The message is shown to the merchant (RN19). */
public class ConfiguracaoInvalidaException extends RuntimeException {

    public ConfiguracaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
