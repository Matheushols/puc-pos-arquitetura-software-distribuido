package br.pucminas.pulso.financeiro.dominio;

/** Monthly fee life cycle (section 13.2). */
public enum StatusMensalidade {
    ABERTA,
    ATRASADA,
    PAGA,
    CANCELADA
}
