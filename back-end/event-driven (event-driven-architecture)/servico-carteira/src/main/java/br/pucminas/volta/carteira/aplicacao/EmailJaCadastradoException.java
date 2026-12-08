package br.pucminas.volta.carteira.aplicacao;

/** The e-mail already belongs to a user (409). */
public class EmailJaCadastradoException extends RuntimeException {

    public EmailJaCadastradoException(String mensagem) {
        super(mensagem);
    }
}
