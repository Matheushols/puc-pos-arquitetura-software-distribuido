package br.pucminas.hospeda.negocio;

import java.security.SecureRandom;

/**
 * Booking codes like {@code HSP-7K3QX9}: random, so a partner cannot guess its neighbour's (section 19, API1),
 * and without 0/O, 1/I/L, which get mixed up on the phone.
 */
final class GeradorDeCodigo {

    private static final String ALFABETO = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private GeradorDeCodigo() {
    }

    static String novo() {
        StringBuilder codigo = new StringBuilder("HSP-");
        for (int i = 0; i < 6; i++) {
            codigo.append(ALFABETO.charAt(ALEATORIO.nextInt(ALFABETO.length())));
        }
        return codigo.toString();
    }
}
