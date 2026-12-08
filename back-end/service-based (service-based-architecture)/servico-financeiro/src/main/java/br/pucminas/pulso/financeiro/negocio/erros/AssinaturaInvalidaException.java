package br.pucminas.pulso.financeiro.negocio.erros;

/** Webhook with a missing, invalid or expired signature (401, section 17). */
public class AssinaturaInvalidaException extends RuntimeException {

    public AssinaturaInvalidaException(String mensagem) {
        super(mensagem);
    }
}
