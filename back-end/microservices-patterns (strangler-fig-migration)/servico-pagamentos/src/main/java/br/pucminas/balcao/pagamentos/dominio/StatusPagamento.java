package br.pucminas.balcao.pagamentos.dominio;

/** Section 17.3, plus the two states before the authorization. */
public enum StatusPagamento {
    PENDENTE, NA_RETIRADA, PRE_AUTORIZADO, RECUSADO, CAPTURADO, CANCELADO, ESTORNADO;

    public boolean aberto() {
        return this == PRE_AUTORIZADO || this == NA_RETIRADA;
    }
}
