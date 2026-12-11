package br.pucminas.aval.solicitacoes.dominio;

/** 410: the offer existed but its 72 hours are over (RN11). */
public class OfertaExpiradaException extends RuntimeException {

    public OfertaExpiradaException() {
        super("A oferta expirou. Faça um novo pedido.");
    }
}
