package br.pucminas.volta.engajamento.aplicacao;

/** No profile for this user yet (404). */
public class PerfilNaoEncontradoException extends RuntimeException {

    public PerfilNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
