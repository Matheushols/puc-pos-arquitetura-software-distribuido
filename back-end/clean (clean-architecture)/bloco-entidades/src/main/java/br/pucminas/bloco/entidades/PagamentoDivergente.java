package br.pucminas.bloco.entidades;

/** The amount paid is not what was due on the payment day. There are no partial payments in the MVP. */
public class PagamentoDivergente extends RegraDeNegocioViolada {

    private final Dinheiro devido;

    public PagamentoDivergente(Dinheiro devido, Dinheiro pago) {
        super("valor pago " + pago + " diferente do devido " + devido);
        this.devido = devido;
    }

    public Dinheiro devido() {
        return devido;
    }
}
