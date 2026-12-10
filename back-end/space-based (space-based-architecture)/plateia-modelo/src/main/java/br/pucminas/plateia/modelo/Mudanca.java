package br.pucminas.plateia.modelo;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * One message of the data pump (section 9.4). The state is the whole entity, so the data writer can apply it
 * without asking anything to the grid.
 */
public record Mudanca(
        UUID mudancaId,
        Entidade entidade,
        String id,
        long versao,
        JsonNode estado,
        Instant ocorridaEm) {

    public static final String TOPICO = "plateia.mudancas";

    public static Mudanca de(Entidade entidade, String id, long versao, Object estado, Instant ocorridaEm) {
        return new Mudanca(UUID.randomUUID(), entidade, id, versao, Json.MAPPER.valueToTree(estado), ocorridaEm);
    }

    public static Mudanca de(Lugar lugar, Instant agora) {
        return de(Entidade.LUGAR, lugar.lugarId(), lugar.versao(), lugar, agora);
    }

    public static Mudanca de(Reserva reserva, Instant agora) {
        return de(Entidade.RESERVA, reserva.reservaId(), reserva.versao(), reserva, agora);
    }

    public static Mudanca de(Ingresso ingresso, Instant agora) {
        return de(Entidade.INGRESSO, ingresso.codigo(), ingresso.versao(), ingresso, agora);
    }

    public <T> T estadoComo(Class<T> tipo) {
        return Json.MAPPER.convertValue(estado, tipo);
    }

    public String paraJson() {
        try {
            return Json.MAPPER.writeValueAsString(this);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Mudança não serializável: " + id, e);
        }
    }

    public static Mudanca deJson(String json) {
        try {
            return Json.MAPPER.readValue(json, Mudanca.class);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Mensagem da bomba ilegível", e);
        }
    }
}
