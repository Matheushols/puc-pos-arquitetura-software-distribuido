package br.pucminas.bloco.entidades;

/** An exact ratio of two integers, always kept in lowest terms. Ideal fractions never become repeating decimals. */
public record Razao(long numerador, long denominador) {

    public static final Razao ZERO = new Razao(0, 1);
    public static final Razao UM = new Razao(1, 1);

    public Razao {
        if (denominador <= 0) throw new IllegalArgumentException("denominador deve ser positivo");
        long mdc = mdc(Math.abs(numerador), denominador);
        if (mdc > 1) {
            numerador /= mdc;
            denominador /= mdc;
        }
    }

    public Razao mais(Razao outra) {
        return new Razao(
                Math.addExact(Math.multiplyExact(numerador, outra.denominador),
                        Math.multiplyExact(outra.numerador, denominador)),
                Math.multiplyExact(denominador, outra.denominador));
    }

    @Override
    public String toString() {
        return numerador + "/" + denominador;
    }

    private static long mdc(long a, long b) {
        return b == 0 ? Math.max(a, 1) : mdc(b, a % b);
    }
}
