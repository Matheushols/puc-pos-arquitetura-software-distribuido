package br.pucminas.aval.comum.erros;

/** 422: the data is well formed but a business rule refuses it. */
public class RegraVioladaException extends RuntimeException {

    public RegraVioladaException(String mensagem) {
        super(mensagem);
    }
}
