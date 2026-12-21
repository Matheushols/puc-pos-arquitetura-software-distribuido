package br.pucminas.largada.provas.dominio;

public class ProvaInvalidaException extends RuntimeException {

    public ProvaInvalidaException(String mensagem) {
        super(mensagem);
    }
}
