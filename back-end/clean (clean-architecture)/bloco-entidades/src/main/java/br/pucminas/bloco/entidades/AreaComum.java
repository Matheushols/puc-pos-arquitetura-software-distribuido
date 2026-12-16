package br.pucminas.bloco.entidades;

/** RN13: the bookable common areas and their fees. */
public enum AreaComum {
    SALAO_FESTAS("Salão de festas", Dinheiro.de("150.00")),
    CHURRASQUEIRA("Churrasqueira", Dinheiro.de("80.00"));

    private final String nome;
    private final Dinheiro taxa;

    AreaComum(String nome, Dinheiro taxa) {
        this.nome = nome;
        this.taxa = taxa;
    }

    public String nome() {
        return nome;
    }

    public Dinheiro taxa() {
        return taxa;
    }
}
