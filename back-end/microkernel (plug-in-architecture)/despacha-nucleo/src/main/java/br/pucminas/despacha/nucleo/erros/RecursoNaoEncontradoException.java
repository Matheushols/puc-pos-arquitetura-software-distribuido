package br.pucminas.despacha.nucleo.erros;

/** A store, quote or shipment that does not exist (404). */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
