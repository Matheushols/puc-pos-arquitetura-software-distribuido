package br.pucminas.hospeda.dominio;

/** The booking's current status does not allow the requested action. */
public class TransicaoNaoPermitida extends ExcecaoDeNegocio {

    public TransicaoNaoPermitida(String mensagem) {
        super(mensagem);
    }
}
