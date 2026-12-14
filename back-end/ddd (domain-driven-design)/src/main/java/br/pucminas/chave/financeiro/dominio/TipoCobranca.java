package br.pucminas.chave.financeiro.dominio;

public enum TipoCobranca {
    ALUGUEL,
    /** RN-F05: the debts were larger than the deposit. */
    DIFERENCA_ACERTO,
    /** RN-V03: a disputed repair upheld after the settlement. */
    REPARO
}
