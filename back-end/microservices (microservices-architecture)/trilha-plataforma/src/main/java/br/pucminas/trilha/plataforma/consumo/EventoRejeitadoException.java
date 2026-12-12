package br.pucminas.trilha.plataforma.consumo;

/**
 * The event is readable but breaks a rule of the consumer (it refers to something unknown here, for instance).
 * Retrying does not help: it goes to the DLQ at once.
 */
public class EventoRejeitadoException extends RuntimeException {

    public EventoRejeitadoException(String mensagem) {
        super(mensagem);
    }
}
