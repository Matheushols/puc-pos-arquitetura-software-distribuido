package br.pucminas.volta.carteira.aplicacao;

/** Unknown referral code or invalid data (422). */
public class CadastroRecusadoException extends RuntimeException {

    public CadastroRecusadoException(String mensagem) {
        super(mensagem);
    }
}
