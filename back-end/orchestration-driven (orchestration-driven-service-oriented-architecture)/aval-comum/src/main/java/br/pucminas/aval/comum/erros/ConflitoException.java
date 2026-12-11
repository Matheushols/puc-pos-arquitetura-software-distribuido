package br.pucminas.aval.comum.erros;

/** 409: the resource is not in a state that accepts the operation. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
