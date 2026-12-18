package br.pucminas.rotaviva.painel.grpc;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * What a server stream delivered while the panel listened.
 *
 * @param segundos     how long it listened
 * @param encerramento why the listening stopped
 * @param eventos      the messages received, in order
 */
public record Escuta(int segundos, String encerramento, List<JsonNode> eventos) {
}
