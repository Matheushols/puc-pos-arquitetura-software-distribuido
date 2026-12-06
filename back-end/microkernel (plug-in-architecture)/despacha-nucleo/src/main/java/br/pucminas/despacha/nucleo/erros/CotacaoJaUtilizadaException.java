package br.pucminas.despacha.nucleo.erros;

/** RN17: a quote creates at most one shipment (409). */
public class CotacaoJaUtilizadaException extends RuntimeException {

    public CotacaoJaUtilizadaException(String mensagem) {
        super(mensagem);
    }
}
