package br.pucminas.trilha.plataforma.eventos;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * The common envelope of section 16.2 (contratos/eventos/esquemas/Envelope.json). The same in Java and in Python:
 * {@code dados} stays a JSON tree until the consumer reads it into its own class.
 */
public record Envelope(
        UUID eventoId,
        String tipo,
        int versao,
        Instant ocorridoEm,
        UUID correlacaoId,
        String traceparent,
        JsonNode dados) {

    public static Envelope de(Evento evento, UUID correlacaoId, String traceparent, Instant agora) {
        return new Envelope(UUID.randomUUID(), evento.getClass().getSimpleName(), evento.versao(), agora,
                correlacaoId, traceparent, JsonEventos.mapper().valueToTree(evento));
    }

    public <T> T dadosComo(Class<T> classe) {
        return JsonEventos.converter(dados, classe, tipo);
    }
}
