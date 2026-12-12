package br.pucminas.navalha.web;

import jakarta.servlet.http.HttpServletRequest;

/** Section 9.3: HTMX marks its requests with the {@code HX-Request} header. */
public final class Htmx {

    public static final String CABECALHO = "HX-Request";

    private Htmx() {
    }

    public static boolean requisicao(HttpServletRequest requisicao) {
        return "true".equals(requisicao.getHeader(CABECALHO));
    }

    public static boolean requisicao(String cabecalho) {
        return "true".equals(cabecalho);
    }
}
