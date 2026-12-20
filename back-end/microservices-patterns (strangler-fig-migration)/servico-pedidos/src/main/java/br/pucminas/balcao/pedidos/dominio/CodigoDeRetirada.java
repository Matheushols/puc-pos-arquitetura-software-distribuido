package br.pucminas.balcao.pedidos.dominio;

import java.security.SecureRandom;

/** A code to say out loud at the counter, such as K7M-42: no letter that sounds or looks like another symbol. */
final class CodigoDeRetirada {

    private static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String DIGITOS = "23456789";
    private static final SecureRandom SORTEIO = new SecureRandom();

    private CodigoDeRetirada() {
    }

    static String novo() {
        return "" + um(LETRAS) + um(DIGITOS) + um(LETRAS) + '-' + um(DIGITOS) + um(DIGITOS);
    }

    private static char um(String simbolos) {
        return simbolos.charAt(SORTEIO.nextInt(simbolos.length()));
    }
}
