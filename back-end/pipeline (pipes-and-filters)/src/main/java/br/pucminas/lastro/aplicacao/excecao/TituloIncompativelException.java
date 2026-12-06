package br.pucminas.lastro.aplicacao.excecao;

/** A manual link must still respect direction and exact amount: partial payments are out of the MVP. */
public class TituloIncompativelException extends RuntimeException {

    public TituloIncompativelException(String mensagem) {
        super(mensagem);
    }
}
