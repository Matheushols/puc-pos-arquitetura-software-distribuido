package br.pucminas.plateia.unidade.privacidade;

import br.pucminas.plateia.unidade.erro.Erros;

/** Brazilian CPF validation with the two check digits. */
public final class Cpf {

    private Cpf() {
    }

    /** Returns the 11 digits, or refuses the request with 422. */
    public static String normalizar(String cpf) {
        String digitos = cpf == null ? "" : cpf.replaceAll("\\D", "");
        if (!valido(digitos)) {
            throw Erros.pedidoInvalido("CPF inválido.");
        }
        return digitos;
    }

    static boolean valido(String digitos) {
        if (digitos.length() != 11 || digitos.chars().distinct().count() == 1) {
            return false;
        }
        return digito(digitos, 9) == digitos.charAt(9) - '0' && digito(digitos, 10) == digitos.charAt(10) - '0';
    }

    private static int digito(String digitos, int posicao) {
        int soma = 0;
        for (int i = 0; i < posicao; i++) {
            soma += (digitos.charAt(i) - '0') * (posicao + 1 - i);
        }
        int resto = soma * 10 % 11;
        return resto == 10 ? 0 : resto;
    }

    /** What the gate shows to check the half price document: only the middle digits. */
    public static String mascarar(String digitos) {
        return "***." + digitos.substring(3, 6) + "." + digitos.substring(6, 9) + "-**";
    }
}
