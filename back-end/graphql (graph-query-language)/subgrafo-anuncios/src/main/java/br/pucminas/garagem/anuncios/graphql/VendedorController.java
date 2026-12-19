package br.pucminas.garagem.anuncios.graphql;

import java.util.concurrent.CompletableFuture;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.anuncios.dominio.Anuncio;
import br.pucminas.garagem.plataforma.paginacao.Conexao;
import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.paginacao.Pagina;
import graphql.schema.DataFetchingEnvironment;

/** What this subgraph adds to {@code Vendedor}: the seller's active ads. */
@Controller
class VendedorController {

    @SchemaMapping(typeName = "Vendedor")
    String id(Vendedor vendedor) {
        return Id.VENDEDOR.publicar(vendedor.vendedorId());
    }

    @SchemaMapping(typeName = "Vendedor")
    CompletableFuture<Conexao<Anuncio, Contagem>> anuncios(Vendedor vendedor, @Argument int first,
            @Argument String after, DataFetchingEnvironment ambiente) {
        Pagina pagina = Pagina.de(first, after);
        return Carregadores.ativos(ambiente)
                .load(new Carregadores.AtivosDoVendedor(vendedor.vendedorId(), pagina))
                .thenApply(itens -> AnuncioController.conexao(itens, pagina,
                        new Contagem.DosAtivos(vendedor.vendedorId())));
    }
}
