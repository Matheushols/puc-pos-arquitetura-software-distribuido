package br.pucminas.lastro.dominio;

public class TituloJaBaixadoException extends RuntimeException {

    public TituloJaBaixadoException(long tituloId) {
        super("O título %d já foi baixado.".formatted(tituloId));
    }
}
