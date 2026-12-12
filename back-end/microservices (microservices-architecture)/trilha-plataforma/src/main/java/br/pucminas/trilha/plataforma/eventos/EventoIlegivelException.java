package br.pucminas.trilha.plataforma.eventos;

/** The message cannot be read as the contract says. Retrying does not help: it goes to the DLQ at once. */
public class EventoIlegivelException extends RuntimeException {

    public EventoIlegivelException(String mensagem) {
        super(mensagem);
    }

    public EventoIlegivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
