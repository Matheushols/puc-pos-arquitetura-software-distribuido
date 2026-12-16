package br.pucminas.bloco.entidades;

/** RN07: penalty and interest of a late payment, each rounded to cents. */
public record Encargos(long diasDeAtraso, Dinheiro multa, Dinheiro juros) {

    public static final Encargos NENHUM = new Encargos(0, Dinheiro.ZERO, Dinheiro.ZERO);

    public Dinheiro total() {
        return multa.mais(juros);
    }

    public boolean existem() {
        return total().ehPositivo();
    }
}
