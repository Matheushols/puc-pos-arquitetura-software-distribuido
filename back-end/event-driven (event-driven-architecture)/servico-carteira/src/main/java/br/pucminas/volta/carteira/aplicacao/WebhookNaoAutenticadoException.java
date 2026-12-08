package br.pucminas.volta.carteira.aplicacao;

/** PIX webhook without a valid signature (401). */
public class WebhookNaoAutenticadoException extends RuntimeException {

    public WebhookNaoAutenticadoException(String mensagem) {
        super(mensagem);
    }
}
