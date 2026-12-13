package br.pucminas.plantao.modelo.excecoes;

/** A business rule refused the action. The message is written for the person at the screen. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
