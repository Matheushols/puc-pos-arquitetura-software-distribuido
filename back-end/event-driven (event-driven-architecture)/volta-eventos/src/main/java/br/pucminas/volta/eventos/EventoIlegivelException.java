package br.pucminas.volta.eventos;

/**
 * The message cannot become an event: invalid JSON, missing fields or an unknown version.
 * Retrying never helps, so consumers send it straight to the dead letter topic (section 10.4).
 */
public class EventoIlegivelException extends RuntimeException {

    public EventoIlegivelException(String mensagem) {
        super(mensagem);
    }

    public EventoIlegivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
