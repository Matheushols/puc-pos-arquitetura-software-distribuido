package br.pucminas.trilha.testes;

import br.pucminas.trilha.plataforma.eventos.Envelope;
import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.plataforma.eventos.JsonEventos;
import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Event contract tests (section 20.1, T24). A producer checks that what it publishes matches
 * contratos/eventos/esquemas; a consumer checks that it reads the example of contratos/eventos/exemplos.
 * Removing or renaming a field on either side breaks the build of that service, not the other team's production.
 */
public final class ContratoDeEventos {

    private static final String PASTA = "trilha-testes/contratos/";
    private static final JsonSchemaFactory FABRICA = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
    private static final SchemaValidatorsConfig CONFIGURACAO = SchemaValidatorsConfig.builder()
            .formatAssertionsEnabled(true)
            .build();

    private ContratoDeEventos() {
    }

    /** The producer side: the envelope and the data of a real event must follow the schemas. */
    public static void verificarPublicacao(Evento evento) {
        Envelope envelope = Envelope.de(evento, UUID.randomUUID(), null, Instant.now());
        JsonNode json = JsonEventos.mapper().valueToTree(envelope);
        assertThat(violacoes("Envelope", json)).as("envelope de %s", envelope.tipo()).isEmpty();
        assertThat(violacoes(envelope.tipo(), json.get("dados"))).as("dados de %s", envelope.tipo()).isEmpty();
    }

    /** The consumer side: the example of the contract is read into the consumer's own class. */
    public static <T> T lerExemplo(Class<T> classe) {
        Envelope envelope = JsonEventos.ler(texto("exemplos/" + classe.getSimpleName() + ".json"));
        return envelope.dadosComo(classe);
    }

    public static Set<ValidationMessage> violacoes(String tipo, JsonNode json) {
        try (InputStream esquema = recurso("esquemas/" + tipo + ".json")) {
            JsonSchema validador = FABRICA.getSchema(esquema, CONFIGURACAO);
            return validador.validate(json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String texto(String caminho) {
        try (InputStream entrada = recurso(caminho)) {
            return new String(entrada.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static InputStream recurso(String caminho) {
        InputStream entrada = ContratoDeEventos.class.getClassLoader().getResourceAsStream(PASTA + caminho);
        if (entrada == null) {
            throw new IllegalArgumentException("Não está no contrato: " + caminho);
        }
        return entrada;
    }
}
