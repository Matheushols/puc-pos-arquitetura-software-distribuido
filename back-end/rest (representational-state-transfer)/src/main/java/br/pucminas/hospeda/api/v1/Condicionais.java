package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.api.erros.PrecondicaoObrigatoria;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.dominio.VersaoDesatualizada;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Section 9.5: the ETag of a booking is {@code "v<version>"}; {@code If-Match} must name the current one. */
final class Condicionais {

    private static final Pattern VERSAO = Pattern.compile("^\\s*\"v(\\d{1,18})\"\\s*$");

    private Condicionais() {
    }

    /** 428 without If-Match; 412 when it does not name a version (the current one is checked by the domain). */
    static long versaoDoIfMatch(String ifMatch, Reserva atual) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new PrecondicaoObrigatoria();
        }
        Matcher versao = VERSAO.matcher(ifMatch);
        if (!versao.matches()) {
            throw new VersaoDesatualizada(atual.versao());
        }
        return Long.parseLong(versao.group(1));
    }

    /** If-None-Match with a list of tags, or {@code *}. Weak tags compare by their value. */
    static boolean nenhumaMudanca(String ifNoneMatch, String etag) {
        if (ifNoneMatch == null) {
            return false;
        }
        for (String tag : ifNoneMatch.split(",")) {
            String limpa = tag.trim().replaceFirst("^W/", "");
            if (limpa.equals("*") || limpa.equals(etag)) {
                return true;
            }
        }
        return false;
    }
}
