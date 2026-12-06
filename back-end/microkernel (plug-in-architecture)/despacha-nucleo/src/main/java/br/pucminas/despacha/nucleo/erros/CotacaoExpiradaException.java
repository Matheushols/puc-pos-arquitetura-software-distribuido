package br.pucminas.despacha.nucleo.erros;

/** RN17: the quote is older than its validity (410). */
public class CotacaoExpiradaException extends RuntimeException {

    public CotacaoExpiradaException(String mensagem) {
        super(mensagem);
    }
}
