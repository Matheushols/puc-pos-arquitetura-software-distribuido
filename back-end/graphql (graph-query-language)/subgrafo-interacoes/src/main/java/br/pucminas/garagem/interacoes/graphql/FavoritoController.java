package br.pucminas.garagem.interacoes.graphql;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.interacoes.dominio.CodigoErro;
import br.pucminas.garagem.interacoes.dominio.Favorito;
import br.pucminas.garagem.interacoes.dominio.Favoritos;
import br.pucminas.garagem.interacoes.dominio.GestaoDeFavoritos;
import br.pucminas.garagem.interacoes.dominio.Resultado;
import br.pucminas.garagem.interacoes.dominio.Violacao;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Conexao;
import br.pucminas.garagem.plataforma.paginacao.Cursor;
import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.paginacao.Pagina;

@Controller
class FavoritoController {

    private final GestaoDeFavoritos gestao;
    private final Favoritos favoritos;

    FavoritoController(GestaoDeFavoritos gestao, Favoritos favoritos) {
        this.gestao = gestao;
        this.favoritos = favoritos;
    }

    record FavoritarPayload(Anuncio anuncio, List<Violacao> erros) {
    }

    @QueryMapping
    Conexao<Favorito, UUID> meusFavoritos(@Argument int first, @Argument String after,
            @ContextValue Identidade identidade) {
        UUID comprador = identidade.exigirLogin();
        Pagina pagina = Pagina.de(first, after);
        return Conexao.montar(favoritos.doComprador(comprador, pagina), pagina,
                favorito -> new Cursor(favorito.criadoEm(), favorito.anuncioId()), comprador);
    }

    @SchemaMapping(typeName = "AnuncioEdge")
    Anuncio node(Conexao.Aresta<Favorito> aresta) {
        return new Anuncio(aresta.node().anuncioId());
    }

    @SchemaMapping(typeName = "AnuncioConnection")
    int totalCount(Conexao<Favorito, UUID> conexao) {
        return favoritos.contarDoComprador(conexao.contagem());
    }

    @MutationMapping
    FavoritarPayload favoritar(@Argument String anuncioId, @ContextValue Identidade identidade) {
        UUID comprador = identidade.exigirLogin();
        return sobre(anuncioId, id -> gestao.favoritar(comprador, id));
    }

    @MutationMapping
    FavoritarPayload desfavoritar(@Argument String anuncioId, @ContextValue Identidade identidade) {
        UUID comprador = identidade.exigirLogin();
        return sobre(anuncioId, id -> gestao.desfavoritar(comprador, id));
    }

    private static FavoritarPayload sobre(String anuncioId, Function<UUID, Resultado<UUID>> comando) {
        Resultado<UUID> resultado = Id.ANUNCIO.ler(anuncioId).map(comando)
                .orElseGet(() -> Resultado.recusado(new Violacao(List.of("anuncioId"),
                        CodigoErro.ANUNCIO_INDISPONIVEL, "Anúncio não encontrado")));
        return new FavoritarPayload(resultado.valor() == null ? null : new Anuncio(resultado.valor()),
                resultado.violacoes());
    }
}
