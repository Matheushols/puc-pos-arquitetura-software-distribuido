package br.pucminas.lastro.aplicacao.excecao;

public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String recurso, long id) {
        super("%s %d não encontrado(a).".formatted(recurso, id));
    }
}
