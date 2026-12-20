package br.pucminas.balcao.pagamentos.eventos;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

/** The common envelope of section 13.2 (CloudEvents, structured mode) as this service reads it. */
public record Evento(UUID id, String tipo, UUID pedidoId, Instant instante, JsonNode dados) {

    public static Evento ler(ObjectMapper json, String mensagem) {
        try {
            JsonNode envelope = json.readTree(mensagem);
            return new Evento(UUID.fromString(envelope.required("id").asText()), envelope.required("type").asText(),
                    UUID.fromString(envelope.required("subject").asText()),
                    Instant.parse(envelope.required("time").asText()), envelope.required("data"));
        } catch (JsonProcessingException | RuntimeException erro) {
            throw new EventoInvalidoException("Evento fora do contrato.", erro);
        }
    }

    public <T> T dadosComo(ObjectMapper json, Class<T> tipo) {
        try {
            return json.treeToValue(dados, tipo);
        } catch (JsonProcessingException erro) {
            throw new EventoInvalidoException("Dados de " + this.tipo + " fora do contrato.", erro);
        }
    }
}
