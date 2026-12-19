package br.pucminas.garagem.interacoes.dominio;

import java.util.List;

/** Either the value or the violations. */
public record Resultado<T>(T valor, List<Violacao> violacoes) {

    public static <T> Resultado<T> ok(T valor) {
        return new Resultado<>(valor, List.of());
    }

    public static <T> Resultado<T> recusado(Violacao violacao) {
        return new Resultado<>(null, List.of(violacao));
    }
}
