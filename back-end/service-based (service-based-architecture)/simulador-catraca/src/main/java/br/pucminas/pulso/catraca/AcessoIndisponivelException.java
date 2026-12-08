package br.pucminas.pulso.catraca;

/** No answer from the Acesso service within the time limit, or an answer that cannot be trusted. */
public class AcessoIndisponivelException extends Exception {

    public AcessoIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
