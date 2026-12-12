package br.pucminas.navalha.modelo.excecoes;

/** A business rule refused the action. The message is written for the person using the screen. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
