package br.pucminas.volta.compras.dominio;

/** RN02: a decided purchase cannot be decided the other way. */
public class TransicaoInvalidaException extends RuntimeException {

    public TransicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
