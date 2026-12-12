package br.pucminas.navalha.modelo.dados;

/** What the PIX webhook did with a payment notice. */
public enum ResultadoPagamento {
    CONFIRMADO,
    JA_PAGO,
    PAGO_APOS_EXPIRAR
}
