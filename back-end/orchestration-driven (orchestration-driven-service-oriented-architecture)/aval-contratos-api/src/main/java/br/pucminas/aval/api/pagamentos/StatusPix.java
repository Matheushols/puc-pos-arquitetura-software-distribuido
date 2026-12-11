package br.pucminas.aval.api.pagamentos;

public enum StatusPix {
    PAGO,
    /** Missing key, closed account or another holder: retrying the same key will not help (RN15). */
    FALHA_DEFINITIVA
}
