package br.pucminas.bloco.entidades;

/** Section 13.2. {@code VENCIDA} is never stored: it is what an unpaid charge is after its due date. */
public enum StatusCobranca {
    EMITIDA, VENCIDA, PAGA, PAGA_COM_ENCARGOS
}
