package br.pucminas.largada.inscricoes.dominio;

/** Valid CPFs from a sequence, the same rule the load simulator uses. */
public final class GeradorDeCpf {

    private GeradorDeCpf() {
    }

    public static String de(long sequencia) {
        int[] d = new int[11];
        String base = "%09d".formatted(100_000_000 + sequencia % 800_000_000);
        for (int i = 0; i < 9; i++) {
            d[i] = base.charAt(i) - '0';
        }
        d[9] = digito(d, 9);
        d[10] = digito(d, 10);
        StringBuilder cpf = new StringBuilder();
        for (int v : d) {
            cpf.append(v);
        }
        return cpf.toString();
    }

    private static int digito(int[] d, int quantos) {
        int soma = 0;
        for (int i = 0; i < quantos; i++) {
            soma += d[i] * (quantos + 1 - i);
        }
        int resto = soma * 10 % 11;
        return resto == 10 ? 0 : resto;
    }
}
