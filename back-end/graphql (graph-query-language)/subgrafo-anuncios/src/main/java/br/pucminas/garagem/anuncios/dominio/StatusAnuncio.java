package br.pucminas.garagem.anuncios.dominio;

import java.util.Set;

/** Life cycle of section 17.1. */
public enum StatusAnuncio {
    RASCUNHO, ATIVO, PAUSADO, VENDIDO, SUSPENSO;

    public boolean podeIrPara(StatusAnuncio destino) {
        return destinos().contains(destino);
    }

    /** A sold ad keeps its page, so that old links still explain what happened. */
    public boolean publico() {
        return this == ATIVO || this == VENDIDO;
    }

    private Set<StatusAnuncio> destinos() {
        return switch (this) {
            case RASCUNHO, PAUSADO, SUSPENSO -> Set.of(ATIVO);
            case ATIVO -> Set.of(PAUSADO, VENDIDO, SUSPENSO);
            case VENDIDO -> Set.of();
        };
    }
}
