package br.pucminas.pulso.financeiro.dominio;

public enum OrigemPagamento {
    /** Paid at the front desk or by card when enrolling (RN16). */
    ADESAO,
    /** Payment gateway notice (webhook). */
    GATEWAY,
    /** Manual payment registered by Financeiro at the front desk. */
    BALCAO
}
