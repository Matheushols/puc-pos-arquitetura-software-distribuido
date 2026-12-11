package br.pucminas.aval.credito.dominio;

public enum StatusAnalise {
    PENDENTE,
    APROVADA,
    RECUSADA,
    /** 24 hours without a decision (RN07). */
    EXPIRADA
}
