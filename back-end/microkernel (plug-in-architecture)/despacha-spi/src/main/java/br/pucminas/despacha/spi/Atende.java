package br.pucminas.despacha.spi;

import java.util.List;

public record Atende(List<OpcaoOferecida> opcoes) implements ResultadoCotacao {

    public Atende {
        opcoes = List.copyOf(opcoes);
    }

    public static Atende com(OpcaoOferecida opcao) {
        return new Atende(List.of(opcao));
    }
}
