package br.pucminas.trilha.plataforma.eventos;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.cfg.JsonNodeFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Reads and writes envelopes. Unknown fields are ignored, so a producer can add an optional field without breaking
 * anyone; a missing primitive field fails, so removing a field is caught (T24). Money stays decimal, never double.
 */
public final class JsonEventos {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN)
            // Keeps 197.00 as 197.00 when the event goes through a tree: money keeps its scale.
            .configure(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES, false)
            .build();

    private JsonEventos() {
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String escrever(Envelope envelope) {
        try {
            return MAPPER.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Envelope não serializável: " + envelope.tipo(), e);
        }
    }

    /** Only the type, so a consumer skips events it does not handle without reading their data. */
    public static String tipoDe(String json) {
        JsonNode tipo = arvore(json).get("tipo");
        if (tipo == null || !tipo.isTextual()) {
            throw new EventoIlegivelException("Envelope sem tipo.");
        }
        return tipo.asText();
    }

    public static Envelope ler(String json) {
        try {
            Envelope envelope = MAPPER.treeToValue(arvore(json), Envelope.class);
            if (envelope.eventoId() == null || envelope.correlacaoId() == null || envelope.dados() == null
                    || envelope.versao() < 1) {
                throw new EventoIlegivelException("Envelope sem eventoId, correlacaoId, versao ou dados.");
            }
            return envelope;
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new EventoIlegivelException("Envelope inválido.", e);
        }
    }

    static <T> T converter(JsonNode dados, Class<T> classe, String tipo) {
        try {
            T valor = MAPPER.treeToValue(dados, classe);
            if (valor == null) {
                throw new EventoIlegivelException("Dados vazios em " + tipo + ".");
            }
            return valor;
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new EventoIlegivelException("Dados inválidos para " + tipo + ".", e);
        }
    }

    private static JsonNode arvore(String json) {
        try {
            JsonNode raiz = MAPPER.readTree(json);
            if (raiz == null || !raiz.isObject()) {
                throw new EventoIlegivelException("A mensagem não é um objeto JSON.");
            }
            return raiz;
        } catch (JsonProcessingException e) {
            throw new EventoIlegivelException("JSON inválido.", e);
        }
    }
}
