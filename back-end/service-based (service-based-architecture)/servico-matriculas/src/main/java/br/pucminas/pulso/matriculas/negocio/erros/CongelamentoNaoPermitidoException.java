package br.pucminas.pulso.matriculas.negocio.erros;

/** RN04 refused the freeze (422). */
public class CongelamentoNaoPermitidoException extends RuntimeException {

    public CongelamentoNaoPermitidoException(String mensagem) {
        super(mensagem);
    }
}
