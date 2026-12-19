package br.pucminas.garagem.interacoes.dominio;

import java.util.List;

/** A business rule the request broke. It reaches the client as data, in {@code payload.erros}. */
public record Violacao(List<String> campo, CodigoErro codigo, String mensagem) {

    public static Violacao em(String campo, CodigoErro codigo, String mensagem) {
        return new Violacao(List.of("input", campo), codigo, mensagem);
    }
}
