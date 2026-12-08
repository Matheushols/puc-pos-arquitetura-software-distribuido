package br.pucminas.pulso.aulas.negocio.erros;

/** Recurso inexistente (404). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
