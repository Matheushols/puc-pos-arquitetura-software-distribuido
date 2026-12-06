package br.pucminas.despacha.nucleo.erros;

/** Another store already has this CNPJ (409). */
public class LojaJaCadastradaException extends RuntimeException {

    public LojaJaCadastradaException(String mensagem) {
        super(mensagem);
    }
}
