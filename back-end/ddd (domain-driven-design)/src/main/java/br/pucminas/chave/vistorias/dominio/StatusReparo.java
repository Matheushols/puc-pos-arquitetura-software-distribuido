package br.pucminas.chave.vistorias.dominio;

/** RN-V03. */
public enum StatusReparo {
    APONTADO,
    CONTESTADO,
    /** Upheld after the dispute. */
    MANTIDO,
    /** Dropped after the dispute. */
    CANCELADO;

    /** What goes into the deposit settlement. */
    public boolean entraNoAcerto() {
        return this == APONTADO || this == MANTIDO;
    }
}
