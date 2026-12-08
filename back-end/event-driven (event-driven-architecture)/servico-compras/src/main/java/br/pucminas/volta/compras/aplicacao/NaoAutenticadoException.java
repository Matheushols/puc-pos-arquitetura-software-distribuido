package br.pucminas.volta.compras.aplicacao;

/** Webhook without a valid signature, from an unknown or inactive store (401). */
public class NaoAutenticadoException extends RuntimeException {

    public NaoAutenticadoException(String mensagem) {
        super(mensagem);
    }
}
