package br.pucminas.volta.eventos;

/** The five area topics of section 9.1. Each one has a dead letter topic with the ".dlq" suffix. */
public enum Topico {
    COMPRAS("compras"),
    ANTIFRAUDE("antifraude"),
    CASHBACK("cashback"),
    CARTEIRA("carteira"),
    ENGAJAMENTO("engajamento");

    public static final int PARTICOES = 6;
    public static final String SUFIXO_DLQ = ".dlq";

    private final String nome;

    Topico(String nome) {
        this.nome = nome;
    }

    public String nome() {
        return nome;
    }

    public String dlq() {
        return nome + SUFIXO_DLQ;
    }
}
