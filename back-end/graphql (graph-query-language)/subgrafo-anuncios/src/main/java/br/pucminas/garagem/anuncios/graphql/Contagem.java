package br.pucminas.garagem.anuncios.graphql;

import java.util.UUID;

import br.pucminas.garagem.anuncios.dominio.FiltroAnuncios;

/** What {@code totalCount} has to count in each connection. */
sealed interface Contagem {

    record DaBusca(FiltroAnuncios filtro) implements Contagem {
    }

    record DoDono(UUID vendedorId) implements Contagem {
    }

    record DosAtivos(UUID vendedorId) implements Contagem {
    }
}
