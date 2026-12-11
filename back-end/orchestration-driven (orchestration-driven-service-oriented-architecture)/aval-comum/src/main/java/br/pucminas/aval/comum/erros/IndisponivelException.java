package br.pucminas.aval.comum.erros;

/** 503: a dependency is down; the caller may try again (an activity retries it). */
public class IndisponivelException extends RuntimeException {

    public IndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public IndisponivelException(String mensagem) {
        super(mensagem);
    }
}
