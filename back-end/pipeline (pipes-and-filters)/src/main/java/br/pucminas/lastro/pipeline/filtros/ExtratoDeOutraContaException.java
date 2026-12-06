package br.pucminas.lastro.pipeline.filtros;

/** RN03: BANKID and ACCTID of the OFX do not match the chosen account. */
public class ExtratoDeOutraContaException extends ExtratoRecusadoException {

    public ExtratoDeOutraContaException() {
        super("O banco ou a conta do extrato não correspondem à conta escolhida.");
    }
}
