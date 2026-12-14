package br.pucminas.chave.financeiro.dominio;

/** Section 16.3. */
public enum StatusCobranca {
    ABERTA,
    VENCIDA,
    PAGA,
    PAGA_COM_ENCARGOS,
    /** Deducted from the deposit in the settlement. */
    COMPENSADA;

    public boolean emAberto() {
        return this == ABERTA || this == VENCIDA;
    }
}
