package br.pucminas.rango.business.excecao;

/** Base for every violation of a business rule on a well-formed request. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
