package br.pucminas.garagem.anuncios.graphql;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.dataloader.DataLoader;
import org.springframework.graphql.execution.BatchLoaderRegistry;
import org.springframework.stereotype.Component;

import br.pucminas.garagem.anuncios.dominio.AlteracaoDePreco;
import br.pucminas.garagem.anuncios.dominio.Anuncio;
import br.pucminas.garagem.anuncios.dominio.Anuncios;
import br.pucminas.garagem.anuncios.dominio.Foto;
import br.pucminas.garagem.anuncios.dominio.Fotos;
import br.pucminas.garagem.plataforma.paginacao.Pagina;
import graphql.schema.DataFetchingEnvironment;
import reactor.core.publisher.Mono;

/**
 * DataLoaders of the fields that take arguments, which {@code @BatchMapping} does not support. Each one gathers the
 * keys of the whole operation and runs one query.
 */
@Component
class Carregadores {

    private static final String FOTOS = "fotos";
    private static final String HISTORICOS = "historicos";
    private static final String ATIVOS = "anunciosAtivos";
    private static final String TOTAIS = "totaisDeAtivos";

    record AtivosDoVendedor(UUID vendedorId, Pagina pagina) {
    }

    Carregadores(BatchLoaderRegistry registro, Anuncios anuncios, Fotos fotos) {
        registrar(registro, FOTOS, fotos::dosAnuncios);
        registrar(registro, HISTORICOS, anuncios::historicos);
        registrar(registro, TOTAIS, anuncios::contarAtivos);
        Function<Collection<AtivosDoVendedor>, Map<AtivosDoVendedor, List<Anuncio>>> ativos =
                chaves -> ativos(anuncios, chaves);
        registrar(registro, ATIVOS, ativos);
    }

    static DataLoader<UUID, List<Foto>> fotos(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(FOTOS);
    }

    static DataLoader<UUID, List<AlteracaoDePreco>> historicos(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(HISTORICOS);
    }

    static DataLoader<UUID, Integer> totaisDeAtivos(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(TOTAIS);
    }

    static DataLoader<AtivosDoVendedor, List<Anuncio>> ativos(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(ATIVOS);
    }

    private static <K, V> void registrar(BatchLoaderRegistry registro, String nome,
            Function<Collection<K>, Map<K, V>> lote) {
        registro.<K, V>forName(nome)
                .registerMappedBatchLoader((chaves, ambiente) -> Mono.fromCallable(() -> lote.apply(chaves)));
    }

    /** One query per distinct page: in a single operation all the sellers usually share the same one. */
    private static Map<AtivosDoVendedor, List<Anuncio>> ativos(Anuncios anuncios, Collection<AtivosDoVendedor> chaves) {
        Map<AtivosDoVendedor, List<Anuncio>> resultado = new HashMap<>();
        chaves.stream().collect(Collectors.groupingBy(AtivosDoVendedor::pagina)).forEach((pagina, grupo) -> {
            Map<UUID, List<Anuncio>> porVendedor = anuncios.ativosDosVendedores(
                    grupo.stream().map(AtivosDoVendedor::vendedorId).toList(), pagina);
            grupo.forEach(chave -> resultado.put(chave, porVendedor.getOrDefault(chave.vendedorId(), List.of())));
        });
        return resultado;
    }
}
