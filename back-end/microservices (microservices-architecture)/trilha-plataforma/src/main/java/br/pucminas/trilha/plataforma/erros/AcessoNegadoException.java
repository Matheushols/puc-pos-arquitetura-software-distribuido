package br.pucminas.trilha.plataforma.erros;

/** The user is authenticated but cannot touch this resource (it belongs to someone else): 403. */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
