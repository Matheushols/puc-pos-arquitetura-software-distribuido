package br.pucminas.pulso.matriculas.dominio;

/** An operation that the current status of the enrollment does not allow. */
public class TransicaoInvalidaException extends RuntimeException {

    public TransicaoInvalidaException(StatusMatricula atual, StatusMatricula esperado) {
        super("A matrícula está %s e a operação exige %s.".formatted(atual, esperado));
    }
}
