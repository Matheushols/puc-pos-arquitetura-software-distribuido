package br.pucminas.bloco.entidades;

import java.util.Collection;

/**
 * RN01: the share of a unit in the condominium, kept as written in the convention ("2/28", not "1/14"), and
 * compared and summed as an exact ratio.
 */
public record FracaoIdeal(long numerador, long denominador) {

    public FracaoIdeal {
        if (numerador <= 0 || denominador <= 0 || numerador > denominador) {
            throw new IllegalArgumentException("fração ideal inválida: " + numerador + "/" + denominador);
        }
    }

    /** "1/28". */
    public static FracaoIdeal de(String texto) {
        String[] partes = texto.trim().split("/");
        if (partes.length != 2) throw new IllegalArgumentException("fração ideal inválida: " + texto);
        return new FracaoIdeal(Long.parseLong(partes[0].trim()), Long.parseLong(partes[1].trim()));
    }

    public Razao razao() {
        return new Razao(numerador, denominador);
    }

    /** The part of {@code total} that belongs to this unit, before rounding. */
    public Dinheiro aplicarA(Dinheiro total) {
        return total.vezes(razao());
    }

    public static Razao somar(Collection<FracaoIdeal> fracoes) {
        return fracoes.stream().map(FracaoIdeal::razao).reduce(Razao.ZERO, Razao::mais);
    }

    /** RN01: the fractions of a condominium add up to exactly 1. */
    public static void exigirSomaUm(Collection<FracaoIdeal> fracoes) {
        Razao soma = somar(fracoes);
        if (!soma.equals(Razao.UM)) throw new FracoesInvalidas(soma);
    }

    @Override
    public String toString() {
        return numerador + "/" + denominador;
    }
}
