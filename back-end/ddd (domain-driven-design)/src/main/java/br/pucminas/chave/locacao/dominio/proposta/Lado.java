package br.pucminas.chave.locacao.dominio.proposta;

/** Who made an offer in the negotiation. */
public enum Lado {
    INTERESSADO,
    PROPRIETARIO;

    public Lado outro() {
        return this == INTERESSADO ? PROPRIETARIO : INTERESSADO;
    }
}
