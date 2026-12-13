package br.pucminas.plantao.modelo.excecoes;

/** Section 14: the change of state is not allowed from the current state. */
public class TransicaoInvalidaException extends RegraNegocioException {

    public TransicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
