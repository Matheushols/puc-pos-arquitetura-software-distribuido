package br.pucminas.volta.antifraude.dominio;

/** The purchase is not waiting for a review: it was approved automatically or already decided (409). */
public class AnaliseJaConcluidaException extends RuntimeException {

    public AnaliseJaConcluidaException(String mensagem) {
        super(mensagem);
    }
}
