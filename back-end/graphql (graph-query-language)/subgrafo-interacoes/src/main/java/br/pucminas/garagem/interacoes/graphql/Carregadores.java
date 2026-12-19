package br.pucminas.garagem.interacoes.graphql;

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

import br.pucminas.garagem.interacoes.dominio.AnuncioRef;
import br.pucminas.garagem.interacoes.dominio.AnunciosRef;
import br.pucminas.garagem.interacoes.dominio.Favoritos;
import br.pucminas.garagem.interacoes.dominio.Pergunta;
import br.pucminas.garagem.interacoes.dominio.Perguntas;
import br.pucminas.garagem.interacoes.dominio.Proposta;
import br.pucminas.garagem.interacoes.dominio.Propostas;
import br.pucminas.garagem.plataforma.paginacao.Pagina;
import graphql.schema.DataFetchingEnvironment;
import reactor.core.publisher.Mono;

/** DataLoaders: each one gathers the keys of the whole operation and runs one query (section 9). */
@Component
class Carregadores {

    private static final String REFERENCIAS = "referencias";
    private static final String PERGUNTAS = "perguntas";
    private static final String TOTAIS_DE_PERGUNTAS = "totaisDePerguntas";
    private static final String PROPOSTAS = "propostas";
    private static final String TOTAIS_DE_PROPOSTAS = "totaisDePropostas";
    private static final String TOTAIS_DE_FAVORITOS = "totaisDeFavoritos";

    record PerguntasDoAnuncio(UUID anuncioId, Pagina pagina) {
    }

    Carregadores(BatchLoaderRegistry registro, AnunciosRef anuncios, Favoritos favoritos, Perguntas perguntas,
            Propostas propostas) {
        Function<Collection<UUID>, Map<UUID, AnuncioRef>> referencias = ids -> anuncios.porIds(ids).stream()
                .collect(Collectors.toMap(AnuncioRef::id, Function.identity()));
        Function<Collection<PerguntasDoAnuncio>, Map<PerguntasDoAnuncio, List<Pergunta>>> paginas =
                chaves -> paginas(perguntas, chaves);
        registrar(registro, REFERENCIAS, referencias);
        registrar(registro, PERGUNTAS, paginas);
        registrar(registro, TOTAIS_DE_PERGUNTAS, perguntas::totais);
        registrar(registro, PROPOSTAS, propostas::dosAnuncios);
        registrar(registro, TOTAIS_DE_PROPOSTAS, propostas::totais);
        registrar(registro, TOTAIS_DE_FAVORITOS, favoritos::totais);
    }

    static DataLoader<UUID, AnuncioRef> referencias(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(REFERENCIAS);
    }

    static DataLoader<PerguntasDoAnuncio, List<Pergunta>> perguntas(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(PERGUNTAS);
    }

    static DataLoader<UUID, Integer> totaisDePerguntas(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(TOTAIS_DE_PERGUNTAS);
    }

    static DataLoader<UUID, List<Proposta>> propostas(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(PROPOSTAS);
    }

    static DataLoader<UUID, Integer> totaisDePropostas(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(TOTAIS_DE_PROPOSTAS);
    }

    static DataLoader<UUID, Integer> totaisDeFavoritos(DataFetchingEnvironment ambiente) {
        return ambiente.getDataLoader(TOTAIS_DE_FAVORITOS);
    }

    private static <K, V> void registrar(BatchLoaderRegistry registro, String nome,
            Function<Collection<K>, Map<K, V>> lote) {
        registro.<K, V>forName(nome)
                .registerMappedBatchLoader((chaves, ambiente) -> Mono.fromCallable(() -> lote.apply(chaves)));
    }

    /** One query per distinct page: in a single operation all the ads usually share the same one. */
    private static Map<PerguntasDoAnuncio, List<Pergunta>> paginas(Perguntas perguntas,
            Collection<PerguntasDoAnuncio> chaves) {
        Map<PerguntasDoAnuncio, List<Pergunta>> resultado = new HashMap<>();
        chaves.stream().collect(Collectors.groupingBy(PerguntasDoAnuncio::pagina)).forEach((pagina, grupo) -> {
            Map<UUID, List<Pergunta>> porAnuncio = perguntas.dosAnuncios(
                    grupo.stream().map(PerguntasDoAnuncio::anuncioId).toList(), pagina);
            grupo.forEach(chave -> resultado.put(chave, porAnuncio.getOrDefault(chave.anuncioId(), List.of())));
        });
        return resultado;
    }
}
