package br.pucminas.trilha.plataforma.erros;

/** The resource does not exist, or is not visible to this user: 404. */
public class NaoEncontradoException extends RuntimeException {

    public NaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
