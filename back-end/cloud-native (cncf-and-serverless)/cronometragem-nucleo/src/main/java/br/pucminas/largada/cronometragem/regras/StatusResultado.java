package br.pucminas.largada.cronometragem.regras;

public enum StatusResultado {
    /** No finish yet. */
    EM_PROVA,
    /** RN09: live result, before the review of the organizer. */
    EXTRAOFICIAL,
    /** RN08: a checkpoint missing or out of order. */
    VERIFICAR,
    OFICIAL,
    DESCLASSIFICADO;

    /** Only these enter the classification. */
    public boolean classifica() {
        return this == EXTRAOFICIAL || this == OFICIAL;
    }
}
