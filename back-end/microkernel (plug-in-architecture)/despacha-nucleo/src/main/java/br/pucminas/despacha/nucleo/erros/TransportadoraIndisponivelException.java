package br.pucminas.despacha.nucleo.erros;

/** The carrier failed while creating or cancelling a shipment, where there is no other option to fall back on (502). */
public class TransportadoraIndisponivelException extends RuntimeException {

    public TransportadoraIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
