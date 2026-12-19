package br.pucminas.garagem.precos.graphql;

import java.math.BigDecimal;

import br.pucminas.garagem.precos.fipe.ModeloFipe;

/** What the gateway brings from the Anúncios subgraph because of {@code @requires}. */
record Anuncio(String id, String codigoFipe, BigDecimal preco, Integer ano) {

    ModeloFipe modelo() {
        return new ModeloFipe(codigoFipe, ano);
    }
}
