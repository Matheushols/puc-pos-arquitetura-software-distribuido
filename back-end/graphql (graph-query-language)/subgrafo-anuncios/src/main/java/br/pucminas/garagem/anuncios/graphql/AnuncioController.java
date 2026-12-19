package br.pucminas.garagem.anuncios.graphql;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.anuncios.dominio.AlteracaoDePreco;
import br.pucminas.garagem.anuncios.dominio.Anuncio;
import br.pucminas.garagem.anuncios.dominio.Anuncios;
import br.pucminas.garagem.anuncios.dominio.FiltroAnuncios;
import br.pucminas.garagem.anuncios.dominio.Foto;
import br.pucminas.garagem.anuncios.dominio.Fotos;
import br.pucminas.garagem.anuncios.dominio.StatusAnuncio;
import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Conexao;
import br.pucminas.garagem.plataforma.paginacao.Cursor;
import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.paginacao.Pagina;
import graphql.schema.DataFetchingEnvironment;

/** Queries and fields of {@code Anuncio}. Every related field goes through a DataLoader (section 9). */
@Controller
class AnuncioController {

    private final Anuncios anuncios;
    private final Fotos fotos;

    AnuncioController(Anuncios anuncios, Fotos fotos) {
        this.anuncios = anuncios;
        this.fotos = fotos;
    }

    @QueryMapping
    Conexao<Anuncio, Contagem> anuncios(@Argument FiltroAnuncios filtro, @Argument int first, @Argument String after) {
        FiltroAnuncios criterios = Objects.requireNonNullElse(filtro, FiltroAnuncios.VAZIO);
        Pagina pagina = Pagina.de(first, after);
        return conexao(anuncios.buscar(criterios, pagina), pagina, new Contagem.DaBusca(criterios));
    }

    @QueryMapping
    Anuncio anuncio(@Argument String id, @ContextValue Identidade identidade) {
        Anuncio anuncio = Id.ANUNCIO.ler(id).flatMap(anuncios::porId)
                .filter(encontrado -> visivel(encontrado, identidade))
                .orElse(null);
        if (anuncio != null && anuncio.status() == StatusAnuncio.ATIVO
                && !identidade.eOVendedor(anuncio.vendedorId())) {
            anuncios.somarVisualizacao(anuncio.id());
        }
        return anuncio;
    }

    @QueryMapping
    Conexao<Anuncio, Contagem> meusAnuncios(@Argument int first, @Argument String after,
            @ContextValue Identidade identidade) {
        UUID vendedor = identidade.exigirVendedor();
        Pagina pagina = Pagina.de(first, after);
        return conexao(anuncios.doVendedor(vendedor, pagina), pagina, new Contagem.DoDono(vendedor));
    }

    @SchemaMapping(typeName = "AnuncioConnection")
    CompletableFuture<Integer> totalCount(Conexao<Anuncio, Contagem> conexao, DataFetchingEnvironment ambiente) {
        return switch (conexao.contagem()) {
            case Contagem.DaBusca busca -> CompletableFuture.completedFuture(anuncios.contar(busca.filtro()));
            case Contagem.DoDono dono -> CompletableFuture.completedFuture(
                    anuncios.contarDoVendedor(dono.vendedorId()));
            case Contagem.DosAtivos ativos -> Carregadores.totaisDeAtivos(ambiente).load(ativos.vendedorId())
                    .thenApply(total -> Objects.requireNonNullElse(total, 0));
        };
    }

    @SchemaMapping
    String id(Anuncio anuncio) {
        return Id.ANUNCIO.publicar(anuncio.id());
    }

    /** Deprecated field, kept until no registered operation uses it (section 13). */
    @SchemaMapping
    int km(Anuncio anuncio) {
        return anuncio.quilometragem();
    }

    @SchemaMapping
    Vendedor vendedor(Anuncio anuncio) {
        return new Vendedor(anuncio.vendedorId());
    }

    @BatchMapping(typeName = "Anuncio")
    Map<Anuncio, Foto> fotoCapa(List<Anuncio> lote) {
        Map<UUID, Foto> capas = fotos.capas(lote.stream().map(Anuncio::id).toList());
        return lote.stream().filter(anuncio -> capas.containsKey(anuncio.id()))
                .collect(Collectors.toMap(Function.identity(), anuncio -> capas.get(anuncio.id())));
    }

    @SchemaMapping
    CompletableFuture<List<Foto>> fotos(Anuncio anuncio, @Argument int first, DataFetchingEnvironment ambiente) {
        return primeiros(first, Carregadores.fotos(ambiente).load(anuncio.id()));
    }

    @SchemaMapping
    CompletableFuture<List<AlteracaoDePreco>> historicoPrecos(Anuncio anuncio, @Argument int first,
            DataFetchingEnvironment ambiente) {
        return primeiros(first, Carregadores.historicos(ambiente).load(anuncio.id()));
    }

    @SchemaMapping
    int visualizacoes(Anuncio anuncio, @ContextValue Identidade identidade) {
        identidade.exigirLogin();
        if (!identidade.eOVendedor(anuncio.vendedorId())) {
            throw ErroDeOperacao.semPermissao("Só o dono vê as métricas do anúncio");
        }
        return anuncio.visualizacoes();
    }

    static Conexao<Anuncio, Contagem> conexao(List<Anuncio> itens, Pagina pagina, Contagem contagem) {
        return Conexao.montar(itens, pagina, anuncio -> new Cursor(anuncio.publicadoEm(), anuncio.id()), contagem);
    }

    private static <T> CompletableFuture<List<T>> primeiros(int first, CompletableFuture<List<T>> itens) {
        int limite = Pagina.de(first, null).primeiros();
        return itens.thenApply(lista -> lista == null ? List.of() : lista.stream().limit(limite).toList());
    }

    private static boolean visivel(Anuncio anuncio, Identidade identidade) {
        return anuncio.status().publico() || identidade.eOVendedor(anuncio.vendedorId())
                || identidade.temPapel(Identidade.MODERADOR);
    }
}
