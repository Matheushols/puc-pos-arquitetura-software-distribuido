package br.pucminas.rotaviva.painel.grpc;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.util.JsonFormat;

/** Protobuf messages as JSON with the field names of the .proto, zero values included. */
public final class Json {

    private static final JsonFormat.Printer IMPRESSORA = JsonFormat.printer()
            .preservingProtoFieldNames()
            .includingDefaultValueFields();
    private static final ObjectMapper MAPEADOR = new ObjectMapper();

    private Json() {
    }

    public static JsonNode de(MessageOrBuilder mensagem) {
        try {
            return MAPEADOR.readTree(IMPRESSORA.print(mensagem));
        } catch (InvalidProtocolBufferException | JsonProcessingException e) {
            throw new IllegalStateException("mensagem sem representacao JSON", e);
        }
    }
}
