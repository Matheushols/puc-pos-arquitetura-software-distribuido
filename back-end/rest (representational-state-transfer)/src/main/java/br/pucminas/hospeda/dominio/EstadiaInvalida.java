package br.pucminas.hospeda.dominio;

/** A period that cannot be a stay: no nights, or more than the API accepts. */
public class EstadiaInvalida extends RequisicaoInvalida {

    public EstadiaInvalida(String mensagem) {
        super(mensagem);
    }
}
