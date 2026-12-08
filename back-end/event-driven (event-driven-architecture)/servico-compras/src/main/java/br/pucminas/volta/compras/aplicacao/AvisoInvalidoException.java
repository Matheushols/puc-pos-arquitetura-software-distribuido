package br.pucminas.volta.compras.aplicacao;

/** The webhook body is not a valid notice (422). */
public class AvisoInvalidoException extends RuntimeException {

    public AvisoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
