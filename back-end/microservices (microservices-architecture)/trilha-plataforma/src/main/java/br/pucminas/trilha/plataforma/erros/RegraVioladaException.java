package br.pucminas.trilha.plataforma.erros;

/** A request breaks a business rule of the service: 422. */
public class RegraVioladaException extends RuntimeException {

    public RegraVioladaException(String mensagem) {
        super(mensagem);
    }
}
