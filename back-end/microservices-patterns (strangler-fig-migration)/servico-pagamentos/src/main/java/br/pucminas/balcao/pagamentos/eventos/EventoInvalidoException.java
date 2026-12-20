package br.pucminas.balcao.pagamentos.eventos;

/** Trying again will not fix it: the event goes straight to the dead letter topic (section 19). */
public class EventoInvalidoException extends RuntimeException {

    public EventoInvalidoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
