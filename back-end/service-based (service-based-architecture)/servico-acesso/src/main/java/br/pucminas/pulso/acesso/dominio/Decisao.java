package br.pucminas.pulso.acesso.dominio;

/** The turnstile's answer: allowed, or denied with the first reason found (RN12). */
public record Decisao(boolean liberar, Motivo motivo, Aviso aviso) {

    public static Decisao liberada(Aviso aviso) {
        return new Decisao(true, null, aviso);
    }

    public static Decisao negada(Motivo motivo) {
        return new Decisao(false, motivo, null);
    }
}
