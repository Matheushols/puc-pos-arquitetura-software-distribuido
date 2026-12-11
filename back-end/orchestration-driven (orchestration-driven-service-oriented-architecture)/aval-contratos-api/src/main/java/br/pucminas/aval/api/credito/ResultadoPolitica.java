package br.pucminas.aval.api.credito;

/** The only thing the flow reads from the policy to choose its path (section 7.2). */
public enum ResultadoPolitica {
    APROVAR,
    MANUAL,
    RECUSAR
}
