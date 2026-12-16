package br.pucminas.hospeda.dominio;

/** A request the caller must fix before sending again (400). */
public class RequisicaoInvalida extends ExcecaoDeNegocio {

    public RequisicaoInvalida(String mensagem) {
        super(mensagem);
    }
}
