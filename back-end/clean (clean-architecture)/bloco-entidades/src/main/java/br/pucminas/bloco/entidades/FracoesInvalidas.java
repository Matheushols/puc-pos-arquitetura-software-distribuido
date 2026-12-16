package br.pucminas.bloco.entidades;

/** RN01: the ideal fractions of the condominium do not add up to 1. */
public class FracoesInvalidas extends RegraDeNegocioViolada {

    private final Razao soma;

    public FracoesInvalidas(Razao soma) {
        super("as frações ideais somam " + soma + ", e não 1");
        this.soma = soma;
    }

    public Razao soma() {
        return soma;
    }
}
