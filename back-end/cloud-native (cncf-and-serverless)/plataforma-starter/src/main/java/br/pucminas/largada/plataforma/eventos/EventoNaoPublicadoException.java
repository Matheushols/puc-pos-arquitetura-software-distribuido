package br.pucminas.largada.plataforma.eventos;

public class EventoNaoPublicadoException extends RuntimeException {

    public EventoNaoPublicadoException(String assunto, Throwable causa) {
        super("Evento " + assunto + " nao confirmado pelo JetStream", causa);
    }
}
