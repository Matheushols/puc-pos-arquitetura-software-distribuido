package br.pucminas.volta.carteira.dominio;

/** RN11: below the minimum or above the available balance (422). */
public class SaqueRecusadoException extends RuntimeException {

    public SaqueRecusadoException(String mensagem) {
        super(mensagem);
    }
}
