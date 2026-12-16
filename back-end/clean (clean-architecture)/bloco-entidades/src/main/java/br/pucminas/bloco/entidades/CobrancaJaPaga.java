package br.pucminas.bloco.entidades;

/** A second payment for the same charge, usually a repeated webhook. */
public class CobrancaJaPaga extends RegraDeNegocioViolada {

    public CobrancaJaPaga(CobrancaId id) {
        super("a cobrança " + id + " já está paga");
    }
}
