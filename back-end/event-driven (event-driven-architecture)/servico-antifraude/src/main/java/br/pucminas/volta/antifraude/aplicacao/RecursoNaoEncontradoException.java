package br.pucminas.volta.antifraude.aplicacao;

/** No evaluation for that purchase (404). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
