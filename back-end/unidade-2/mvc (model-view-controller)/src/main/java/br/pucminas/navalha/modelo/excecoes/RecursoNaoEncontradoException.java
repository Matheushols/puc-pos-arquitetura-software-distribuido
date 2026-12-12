package br.pucminas.navalha.modelo.excecoes;

/** Salon, service, professional or booking that does not exist, or that the caller may not see. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String recurso) {
        super(recurso + " não encontrado");
    }
}
