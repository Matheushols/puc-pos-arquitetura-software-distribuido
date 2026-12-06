package br.pucminas.lastro.aplicacao.excecao;

/** The new order must list every rule exactly once. */
public class OrdemDeRegrasInvalidaException extends RuntimeException {

    public OrdemDeRegrasInvalidaException() {
        super("Informe todos os ids das regras, cada um uma única vez.");
    }
}
