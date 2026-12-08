package br.pucminas.volta.carteira.dominio;

/** RN11: one withdrawal in progress at a time (409). */
public class SaqueEmAndamentoException extends RuntimeException {

    public SaqueEmAndamentoException() {
        super("Já existe um saque em andamento. Aguarde a conclusão para pedir outro.");
    }
}
