package br.pucminas.pulso.matriculas.negocio.erros;

/** A business rule refused the operation (422). */
public class OperacaoNaoPermitidaException extends RuntimeException {

    public OperacaoNaoPermitidaException(String mensagem) {
        super(mensagem);
    }
}
