package br.pucminas.despacha.nucleo.erros;

/** The store has no active plugin to ask (422). */
public class LojaSemTransportadorasException extends RuntimeException {

    public LojaSemTransportadorasException(String mensagem) {
        super(mensagem);
    }
}
