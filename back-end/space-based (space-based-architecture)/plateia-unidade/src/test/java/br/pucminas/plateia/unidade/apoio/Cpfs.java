package br.pucminas.plateia.unidade.apoio;

/** Valid CPFs for tests, made from a sequence number and the two check digits. */
public final class Cpfs {

    private Cpfs() {
    }

    public static String numero(int sequencia) {
        String base = "%09d".formatted(100_000_000 + sequencia);
        int primeiro = digito(base, 10);
        int segundo = digito(base + primeiro, 11);
        return base + primeiro + segundo;
    }

    private static int digito(String digitos, int peso) {
        int soma = 0;
        for (int i = 0; i < digitos.length(); i++) {
            soma += (digitos.charAt(i) - '0') * (peso - i);
        }
        int resto = soma * 10 % 11;
        return resto == 10 ? 0 : resto;
    }
}
