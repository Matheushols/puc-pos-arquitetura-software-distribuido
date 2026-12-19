package br.pucminas.garagem.interacoes.graphql;

import java.util.UUID;

/** Only the id of an ad. The gateway asks the Anúncios subgraph for the rest. */
record Anuncio(UUID uuid) {
}
