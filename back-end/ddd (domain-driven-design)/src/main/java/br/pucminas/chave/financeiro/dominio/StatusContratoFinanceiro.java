package br.pucminas.chave.financeiro.dominio;

public enum StatusContratoFinanceiro {
    ATIVO,
    /** The move-out date is known; the last charge is proportional (RN-F02). */
    EM_SAIDA,
    ACERTADO
}
