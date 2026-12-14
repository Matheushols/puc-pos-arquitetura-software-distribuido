package br.pucminas.chave.comum;

import org.jmolecules.ddd.annotation.ValueObject;

/** A valid CPF, kept with digits only. It never leaves the Locação context in clear (section 20). */
@ValueObject
public record Cpf(String numero) {

    public Cpf {
        String digitos = numero == null ? "" : numero.replaceAll("\\D", "");
        if (!valido(digitos)) throw new IllegalArgumentException("CPF inválido");
        numero = digitos;
    }

    private static boolean valido(String digitos) {
        if (digitos.length() != 11 || digitos.chars().distinct().count() == 1) return false;
        return digitoVerificador(digitos, 9) == digitos.charAt(9) - '0'
                && digitoVerificador(digitos, 10) == digitos.charAt(10) - '0';
    }

    private static int digitoVerificador(String digitos, int posicao) {
        int soma = 0;
        for (int i = 0; i < posicao; i++) {
            soma += (digitos.charAt(i) - '0') * (posicao + 1 - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }

    @Override
    public String toString() {
        return "***.***.***-" + numero.substring(9);
    }
}
