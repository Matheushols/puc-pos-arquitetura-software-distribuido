package br.pucminas.plateia.unidade.privacidade;

import java.security.SecureRandom;

/** Random ids that cannot be guessed, in an alphabet without ambiguous characters. */
public final class Identificadores {

    private static final char[] ALFABETO = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Identificadores() {
    }

    public static String novo(String prefixo, int tamanho) {
        StringBuilder id = new StringBuilder(prefixo);
        for (int i = 0; i < tamanho; i++) {
            id.append(ALFABETO[ALEATORIO.nextInt(ALFABETO.length)]);
        }
        return id.toString();
    }
}
