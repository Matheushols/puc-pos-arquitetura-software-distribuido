package br.pucminas.pulso.financeiro.negocio.erros;

/** Recurso inexistente (404). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
