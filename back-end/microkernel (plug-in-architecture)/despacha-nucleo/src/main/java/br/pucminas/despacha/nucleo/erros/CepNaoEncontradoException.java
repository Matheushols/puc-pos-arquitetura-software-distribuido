package br.pucminas.despacha.nucleo.erros;

/** RN04: a ZIP code with no known range (422). */
public class CepNaoEncontradoException extends RuntimeException {

    public CepNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
