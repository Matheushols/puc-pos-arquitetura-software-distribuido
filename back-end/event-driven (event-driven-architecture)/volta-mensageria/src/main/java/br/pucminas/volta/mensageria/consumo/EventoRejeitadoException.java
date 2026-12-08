package br.pucminas.volta.mensageria.consumo;

/**
 * The event is readable but breaks a state rule of the consumer (for instance, it refers to something that does not
 * exist here). Retrying does not help: it goes to the dead letter topic at once (section 10.4).
 */
public class EventoRejeitadoException extends RuntimeException {

    public EventoRejeitadoException(String mensagem) {
        super(mensagem);
    }
}
