package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;

/** The CPF as stored: eleven digits, with valid check digits. */
public final class Cpf {

    private Cpf() {
    }

    public static String normalizar(String cpf) {
        return cpf == null ? null : cpf.replaceAll("\\D", "");
    }

    public static boolean valido(String cpf) {
        String digitos = normalizar(cpf);
        if (digitos == null || digitos.length() != 11 || digitos.chars().distinct().count() == 1) {
            return false;
        }
        return digito(digitos, 9) == digitos.charAt(9) - '0' && digito(digitos, 10) == digitos.charAt(10) - '0';
    }

    public static String validar(String cpf) {
        if (!valido(cpf)) {
            throw new RegraNegocioException("CPF inválido");
        }
        return normalizar(cpf);
    }

    private static int digito(String digitos, int quantidade) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += (digitos.charAt(i) - '0') * (quantidade + 1 - i);
        }
        int resto = soma * 10 % 11;
        return resto == 10 ? 0 : resto;
    }
}
