package br.pucminas.aval.comum.seguranca;

/** CPF with its two check digits. Only digits are kept; "123.456.789-09" and "12345678909" are the same CPF. */
public final class Cpf {

    private Cpf() {
    }

    public static String normalizar(String cpf) {
        return cpf == null ? "" : cpf.replaceAll("\\D", "");
    }

    public static boolean valido(String cpf) {
        String digitos = normalizar(cpf);
        if (digitos.length() != 11 || digitos.chars().distinct().count() == 1) {
            return false;
        }
        return digito(digitos, 9) == digitos.charAt(9) - '0' && digito(digitos, 10) == digitos.charAt(10) - '0';
    }

    /** Masked for messages and logs: only the last two digits show (section 6.2). */
    public static String mascarado(String cpf) {
        String digitos = normalizar(cpf);
        return digitos.length() < 2 ? "***" : "***.***.***-" + digitos.substring(digitos.length() - 2);
    }

    private static int digito(String digitos, int posicao) {
        int soma = 0;
        for (int i = 0; i < posicao; i++) {
            soma += (digitos.charAt(i) - '0') * (posicao + 1 - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }
}
