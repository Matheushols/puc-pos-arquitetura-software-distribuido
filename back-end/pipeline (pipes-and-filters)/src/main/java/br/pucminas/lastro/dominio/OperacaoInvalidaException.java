package br.pucminas.lastro.dominio;

/** The entry is not in a status that allows the requested action (section 12.2). */
public class OperacaoInvalidaException extends RuntimeException {

    public OperacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
