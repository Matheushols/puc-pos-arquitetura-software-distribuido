package br.pucminas.hospeda.dominio;

/** Base of the rule violations. The API layer decides the HTTP status and the problem type of each one. */
public abstract class ExcecaoDeNegocio extends RuntimeException {

    protected ExcecaoDeNegocio(String mensagem) {
        super(mensagem);
    }
}
