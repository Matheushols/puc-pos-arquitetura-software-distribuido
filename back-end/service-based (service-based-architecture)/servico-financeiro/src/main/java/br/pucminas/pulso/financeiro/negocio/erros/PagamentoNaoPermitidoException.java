package br.pucminas.pulso.financeiro.negocio.erros;

/** A payment the monthly fee does not accept (422). */
public class PagamentoNaoPermitidoException extends RuntimeException {

    public PagamentoNaoPermitidoException(String mensagem) {
        super(mensagem);
    }
}
