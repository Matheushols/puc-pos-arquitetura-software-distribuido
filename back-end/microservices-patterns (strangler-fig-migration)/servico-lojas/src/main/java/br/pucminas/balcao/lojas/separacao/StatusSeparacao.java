package br.pucminas.balcao.lojas.separacao;

public enum StatusSeparacao {
    /** The order is known, but the store only sees it once the payment is settled. */
    AGUARDANDO_PAGAMENTO,
    A_SEPARAR, PRONTA, RETIRADA, DEVOLVIDA, EXPIRADA, CANCELADA;

    public boolean aberta() {
        return this == A_SEPARAR || this == PRONTA;
    }
}
