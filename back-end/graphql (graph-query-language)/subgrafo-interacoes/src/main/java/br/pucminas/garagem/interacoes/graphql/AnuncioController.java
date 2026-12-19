package br.pucminas.garagem.interacoes.graphql;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.graphql.data.federation.EntityMapping;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.interacoes.dominio.Favoritos;
import br.pucminas.garagem.interacoes.dominio.Pergunta;
import br.pucminas.garagem.interacoes.dominio.Proposta;
import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Conexao;
import br.pucminas.garagem.plataforma.paginacao.Cursor;
import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.plataforma.paginacao.Pagina;
import graphql.schema.DataFetchingEnvironment;

/** The fields this subgraph adds to {@code Anuncio}. */
@Controller
class AnuncioController {

    private final Favoritos favoritos;

    AnuncioController(Favoritos favoritos) {
        this.favoritos = favoritos;
    }

    @EntityMapping("Anuncio")
    List<Anuncio> anuncios(@Argument List<String> idList) {
        return idList.stream().map(id -> Id.ANUNCIO.ler(id).map(Anuncio::new).orElse(null)).toList();
    }

    @SchemaMapping
    String id(Anuncio anuncio) {
        return Id.ANUNCIO.publicar(anuncio.uuid());
    }

    @SchemaMapping
    CompletableFuture<Conexao<Pergunta, UUID>> perguntas(Anuncio anuncio, @Argument int first, @Argument String after,
            DataFetchingEnvironment ambiente) {
        Pagina pagina = Pagina.de(first, after);
        return Carregadores.perguntas(ambiente)
                .load(new Carregadores.PerguntasDoAnuncio(anuncio.uuid(), pagina))
                .thenApply(itens -> Conexao.montar(itens, pagina,
                        pergunta -> new Cursor(pergunta.criadaEm(), pergunta.id()), anuncio.uuid()));
    }

    @SchemaMapping(typeName = "PerguntaConnection")
    CompletableFuture<Integer> totalCount(Conexao<Pergunta, UUID> conexao, DataFetchingEnvironment ambiente) {
        return zeroSeVazio(Carregadores.totaisDePerguntas(ambiente).load(conexao.contagem()));
    }

    @BatchMapping(typeName = "Anuncio")
    Map<Anuncio, Boolean> favoritado(List<Anuncio> lote, @ContextValue Identidade identidade) {
        Set<UUID> marcados = favoritos.favoritados(identidade.exigirLogin(),
                lote.stream().map(Anuncio::uuid).toList());
        return lote.stream().collect(Collectors.toMap(Function.identity(),
                anuncio -> marcados.contains(anuncio.uuid())));
    }

    @SchemaMapping
    CompletableFuture<Integer> totalFavoritos(Anuncio anuncio, DataFetchingEnvironment ambiente) {
        return zeroSeVazio(Carregadores.totaisDeFavoritos(ambiente).load(anuncio.uuid()));
    }

    /** API1 (BOLA): the owner is checked here, against the copy of the ad, for each one of them (T12). */
    @SchemaMapping
    CompletableFuture<List<Proposta>> propostas(Anuncio anuncio, @Argument int first,
            @ContextValue Identidade identidade, DataFetchingEnvironment ambiente) {
        int limite = Pagina.de(first, null).primeiros();
        return seForDono(anuncio, identidade, ambiente, () -> Carregadores.propostas(ambiente).load(anuncio.uuid()))
                .thenApply(itens -> itens == null ? List.of() : itens.stream().limit(limite).toList());
    }

    @SchemaMapping
    CompletableFuture<Integer> totalPropostas(Anuncio anuncio, @ContextValue Identidade identidade,
            DataFetchingEnvironment ambiente) {
        return zeroSeVazio(seForDono(anuncio, identidade, ambiente,
                () -> Carregadores.totaisDePropostas(ambiente).load(anuncio.uuid())));
    }

    /**
     * Both loads are asked at once, so that they leave in the same batch. The data is only returned to the owner.
     */
    private static <T> CompletableFuture<T> seForDono(Anuncio anuncio, Identidade identidade,
            DataFetchingEnvironment ambiente, Supplier<CompletableFuture<T>> dados) {
        identidade.exigirLogin();
        return Carregadores.referencias(ambiente).load(anuncio.uuid()).thenCombine(dados.get(), (referencia, valor) -> {
            if (referencia == null || !identidade.eOVendedor(referencia.vendedorId())) {
                throw ErroDeOperacao.semPermissao("Só o dono do anúncio vê as propostas");
            }
            return valor;
        });
    }

    private static CompletableFuture<Integer> zeroSeVazio(CompletableFuture<Integer> total) {
        return total.thenApply(valor -> Objects.requireNonNullElse(valor, 0));
    }
}
