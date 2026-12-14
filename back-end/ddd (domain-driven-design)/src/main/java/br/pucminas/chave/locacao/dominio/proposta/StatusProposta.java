package br.pucminas.chave.locacao.dominio.proposta;

/** Section 16.1. */
public enum StatusProposta {
    EM_NEGOCIACAO,
    ACEITA,
    RECUSADA,
    EXPIRADA,
    /** Another proposal for the same ad was accepted (RN-L03). */
    ENCERRADA
}
