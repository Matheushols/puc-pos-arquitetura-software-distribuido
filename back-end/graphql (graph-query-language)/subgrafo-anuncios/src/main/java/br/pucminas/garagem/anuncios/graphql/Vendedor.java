package br.pucminas.garagem.anuncios.graphql;

import java.util.UUID;

/** Only the id of a {@code Vendedor}. The gateway asks the Vendedores subgraph for the rest. */
record Vendedor(UUID vendedorId) {
}
