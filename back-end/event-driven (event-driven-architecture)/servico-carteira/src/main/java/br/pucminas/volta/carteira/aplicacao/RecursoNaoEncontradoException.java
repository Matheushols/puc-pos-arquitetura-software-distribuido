package br.pucminas.volta.carteira.aplicacao;

/** The user or the PIX payment does not exist (404). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
