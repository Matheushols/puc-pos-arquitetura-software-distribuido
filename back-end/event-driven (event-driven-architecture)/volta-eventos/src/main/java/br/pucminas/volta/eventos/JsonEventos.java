package br.pucminas.volta.eventos;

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
 * Reads and writes envelopes. Unknown fields are ignored (adding an optional field keeps the version, section 9.3);
 * money stays a decimal number, never a double.
 */
public final class JsonEventos {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN)
            // Keeps 40.00 as 40.00 when the envelope goes through a tree: money keeps its scale.
            .configure(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES, false)
            .build();

    private JsonEventos() {
    }

    public static String escrever(Envelope<?> envelope) {
        try {
            return MAPPER.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Envelope não serializável: " + envelope.tipo(), e);
        }
    }

    /** Only the type name, so a consumer can skip events it does not handle without reading them. */
    public static String tipoDe(String json) {
        JsonNode tipo = arvore(json).get("tipo");
        if (tipo == null || !tipo.isTextual()) {
            throw new EventoIlegivelException("Envelope sem tipo.");
        }
        return tipo.asText();
    }

    /** The whole envelope, with {@code dados} typed by the catalog. The version must be the one the catalog knows. */
    public static Envelope<Evento> ler(String json) {
        JsonNode raiz = arvore(json);
        TipoEvento tipo = TipoEvento.porNome(texto(raiz, "tipo"))
                .orElseThrow(() -> new EventoIlegivelException("Tipo fora do catálogo: " + texto(raiz, "tipo")));
        int versao = raiz.path("versao").asInt(-1);
        if (versao != tipo.versao()) {
            throw new EventoIlegivelException("Versão " + versao + " de " + tipo + " desconhecida.");
        }
        try {
            Envelope<Evento> envelope = MAPPER.convertValue(raiz, MAPPER.getTypeFactory()
                    .constructParametricType(Envelope.class, tipo.classe()));
            exigirCabecalho(envelope);
            return envelope;
        } catch (IllegalArgumentException e) {
            throw new EventoIlegivelException("Dados inválidos para " + tipo + ".", e);
        }
    }

    public static ObjectMapper mapper() {
        return MAPPER;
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

    private static String texto(JsonNode raiz, String campo) {
        return raiz.path(campo).asText("");
    }

    private static void exigirCabecalho(Envelope<?> envelope) {
        if (envelope.eventoId() == null || envelope.dados() == null || envelope.correlacaoId() == null) {
            throw new EventoIlegivelException("Envelope sem eventoId, correlacaoId ou dados.");
        }
    }
}
