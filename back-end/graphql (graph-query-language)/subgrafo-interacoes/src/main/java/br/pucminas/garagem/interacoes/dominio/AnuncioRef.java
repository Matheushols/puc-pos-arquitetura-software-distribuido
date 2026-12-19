package br.pucminas.garagem.interacoes.dominio;

import java.math.BigDecimal;
import java.util.UUID;

/** The little this subgraph knows about an ad, learned from events. */
public record AnuncioRef(UUID id, UUID vendedorId, BigDecimal precoAtual, String status) {

    public boolean ativo() {
        return "ATIVO".equals(status);
    }
}
