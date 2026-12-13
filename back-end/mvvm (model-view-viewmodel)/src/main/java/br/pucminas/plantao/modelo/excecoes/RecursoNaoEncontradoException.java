package br.pucminas.plantao.modelo.excecoes;

/** The visit, room or patient the screen refers to does not exist (any more). */
public class RecursoNaoEncontradoException extends RegraNegocioException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
