package br.pucminas.lastro.dominio;

import java.text.Normalizer;
import java.util.Locale;

/**
 * RN07: the bank history is compared in upper case, without accents and without repeated spaces.
 * Rules and contact aliases go through the same function, so they match the same way.
 */
public final class TextoExtrato {

    private TextoExtrato() {
    }

    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcentos.toUpperCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }
}
