package br.pucminas.despacha.nucleo.erros;

/** A shipment can only be cancelled once (409). */
public class EnvioJaCanceladoException extends RuntimeException {

    public EnvioJaCanceladoException(String mensagem) {
        super(mensagem);
    }
}
