package br.pucminas.garagem.vendedores.graphql;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.dataloader.DataLoader;
import org.springframework.graphql.data.federation.EntityMapping;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.graphql.execution.BatchLoaderRegistry;
import org.springframework.stereotype.Controller;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;
import br.pucminas.garagem.plataforma.identidade.Identidade;
import br.pucminas.garagem.plataforma.paginacao.Id;
import br.pucminas.garagem.vendedores.dominio.Reputacao;
import br.pucminas.garagem.vendedores.dominio.Vendedor;
import br.pucminas.garagem.vendedores.dominio.Vendedores;
import graphql.schema.DataFetchingEnvironment;
import reactor.core.publisher.Mono;

/** The {@code Vendedor} type. The phone is checked here too, and not only by the directive in the gateway. */
@Controller
class VendedorController {

    private static final String CONTATOS = "contatosRevelados";

    private final Vendedores vendedores;

    VendedorController(Vendedores vendedores, BatchLoaderRegistry registro) {
        this.vendedores = vendedores;
        registro.<UUID, Integer>forName(CONTATOS).registerMappedBatchLoader((ids, ambiente) ->
                Mono.fromCallable(() -> vendedores.contatosRevelados(ids)));
    }

    @QueryMapping
    Vendedor vendedor(@Argument String id) {
        return Id.VENDEDOR.ler(id).flatMap(uuid -> vendedores.porIds(List.of(uuid)).stream().findFirst())
                .orElse(null);
    }

    /** Same order as the representations. Repeated sellers are asked only once (T02). */
    @EntityMapping("Vendedor")
    List<Vendedor> vendedores(@Argument List<String> idList) {
        List<UUID> ids = idList.stream().map(Id.VENDEDOR::ler).flatMap(Optional::stream).distinct().toList();
        Map<UUID, Vendedor> encontrados = ids.isEmpty() ? Map.of() : vendedores.porIds(ids).stream()
                .collect(Collectors.toMap(Vendedor::id, Function.identity()));
        return idList.stream().map(id -> Id.VENDEDOR.ler(id).map(encontrados::get).orElse(null)).toList();
    }

    @SchemaMapping
    String id(Vendedor vendedor) {
        return Id.VENDEDOR.publicar(vendedor.id());
    }

    @BatchMapping(typeName = "Vendedor")
    Map<Vendedor, Reputacao> reputacao(List<Vendedor> lote) {
        Map<UUID, Reputacao> reputacoes = vendedores.reputacoes(ids(lote));
        return lote.stream().collect(Collectors.toMap(Function.identity(),
                vendedor -> reputacoes.getOrDefault(vendedor.id(), Reputacao.SEM_AVALIACOES)));
    }

    @BatchMapping(typeName = "Vendedor")
    Map<Vendedor, String> telefone(List<Vendedor> lote, @ContextValue Identidade identidade) {
        UUID comprador = identidade.exigirLogin();
        Map<Boolean, List<Vendedor>> porDono = lote.stream()
                .collect(Collectors.partitioningBy(vendedor -> identidade.eOVendedor(vendedor.id())));
        Map<UUID, String> telefones = new HashMap<>();
        if (!porDono.get(false).isEmpty()) {
            telefones.putAll(vendedores.revelarTelefones(ids(porDono.get(false)), comprador));
        }
        if (!porDono.get(true).isEmpty()) {
            telefones.putAll(vendedores.telefones(ids(porDono.get(true))));
        }
        return lote.stream().collect(Collectors.toMap(Function.identity(), vendedor -> telefones.get(vendedor.id())));
    }

    @SchemaMapping
    CompletableFuture<Integer> contatosRevelados(Vendedor vendedor, @ContextValue Identidade identidade,
            DataFetchingEnvironment ambiente) {
        identidade.exigirLogin();
        if (!identidade.eOVendedor(vendedor.id())) {
            throw ErroDeOperacao.semPermissao("Só o próprio vendedor vê os contatos revelados");
        }
        DataLoader<UUID, Integer> contatos = ambiente.getDataLoader(CONTATOS);
        return contatos.load(vendedor.id()).thenApply(total -> Objects.requireNonNullElse(total, 0));
    }

    private static List<UUID> ids(List<Vendedor> lote) {
        return lote.stream().map(Vendedor::id).toList();
    }
}
