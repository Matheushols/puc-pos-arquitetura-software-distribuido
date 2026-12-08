package br.pucminas.volta.compras.aplicacao;

/** The store or the purchase does not exist (404). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
