package br.pucminas.chave.locacao.dominio.contrato;

public enum Signatario {
    PROPRIETARIO,
    INQUILINO,
    /** Only with a guarantee by surety. */
    FIADOR
}
