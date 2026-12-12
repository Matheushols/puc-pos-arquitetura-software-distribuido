package br.pucminas.navalha.modelo.excecoes;

/** Section 14: the booking is not in a state that allows the change. */
public class TransicaoInvalidaException extends RegraNegocioException {

    public TransicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
