package br.pucminas.trilha.plataforma.erros;

/** The resource is not in a state that allows the operation: 409. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
