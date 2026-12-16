package br.pucminas.hospeda.dominio;

/** A visible resource, but an action the caller may not take on it. */
public class ForaDoEscopo extends ExcecaoDeNegocio {

    public ForaDoEscopo(String mensagem) {
        super(mensagem);
    }
}
