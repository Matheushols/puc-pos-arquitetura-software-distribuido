package br.coop.sol.adesao;

/** A valid CPF, digits only. It never leaves this module, and only its hash is stored. */
public record Cpf(String numero) {

    public Cpf {
        numero = numero == null ? "" : numero.replaceAll("[.\\-\\s]", "");
        if (!valido(numero)) {
            throw new IllegalArgumentException("CPF inválido");
        }
    }

    private static boolean valido(String digitos) {
        return digitos.matches("\\d{11}") && digitos.chars().distinct().count() > 1
                && verificador(digitos, 9) == digitos.charAt(9) - '0'
                && verificador(digitos, 10) == digitos.charAt(10) - '0';
    }

    private static int verificador(String digitos, int posicao) {
        int soma = 0;
        for (int i = 0; i < posicao; i++) {
            soma += (digitos.charAt(i) - '0') * (posicao + 1 - i);
        }
        return soma * 10 % 11 % 10;
    }

    @Override
    public String toString() {
        return "***.***.***-" + numero.substring(9);
    }
}
