package br.pucminas.garagem.plataforma.federacao;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.graphql.data.federation.FederationSchemaFactory;

import graphql.schema.DataFetcher;
import graphql.schema.FieldCoordinates;
import graphql.schema.GraphQLSchema;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.TypeDefinitionRegistry;

/**
 * Executable schema with {@code _entities} and {@code _service}. The SDL given to the composition is the one written
 * in the {@code .graphqls} files: the one the library prints also repeats the definitions of the federation
 * directives, and the composer refuses them as duplicates.
 */
public final class EsquemaFederado {

    private static final String ARQUIVOS = "classpath*:graphql/*.graphqls";

    private final FederationSchemaFactory fabrica;

    public EsquemaFederado(FederationSchemaFactory fabrica) {
        this.fabrica = fabrica;
    }

    public GraphQLSchema criar(TypeDefinitionRegistry tipos, RuntimeWiring ligacoes) {
        GraphQLSchema esquema = fabrica.createGraphQLSchema(tipos, ligacoes);
        String sdl = lerSdl();
        DataFetcher<String> doRepositorio = ambiente -> sdl;
        return esquema.transform(novo -> novo.codeRegistry(esquema.getCodeRegistry().transform(registro ->
                registro.dataFetcher(FieldCoordinates.coordinates("_Service", "sdl"), doRepositorio))));
    }

    private static String lerSdl() {
        try {
            return Arrays.stream(new PathMatchingResourcePatternResolver().getResources(ARQUIVOS))
                    .map(EsquemaFederado::ler).collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String ler(Resource arquivo) {
        try {
            return arquivo.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
