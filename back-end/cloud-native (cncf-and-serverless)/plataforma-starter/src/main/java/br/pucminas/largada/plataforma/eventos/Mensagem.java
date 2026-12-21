package br.pucminas.largada.plataforma.eventos;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;

/** One message of a JetStream stream, already out of NATS. */
public record Mensagem(String assunto, String id, byte[] corpo, Instant publicadaEm, int entrega, ObjectMapper json) {

    public <T> T dados(Class<T> tipo) {
        try {
            return json.readValue(corpo, tipo);
        } catch (IOException erro) {
            throw new UncheckedIOException("Mensagem " + id + " fora do contrato de " + tipo.getSimpleName(), erro);
        }
    }
}
