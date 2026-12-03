package br.pucminas.rango.business.excecao;

public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String recurso, Object identificador) {
        super("%s %s não encontrado.".formatted(recurso, identificador));
    }
}
