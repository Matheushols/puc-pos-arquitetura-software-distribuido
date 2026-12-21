package br.pucminas.largada.inscricoes.dominio;

/** @param tipo the last part of the Problem Details type, which the client can test */
public class InscricaoRecusadaException extends RuntimeException {

    private final String tipo;

    public InscricaoRecusadaException(String tipo, String mensagem) {
        super(mensagem);
        this.tipo = tipo;
    }

    public String tipo() {
        return tipo;
    }
}
