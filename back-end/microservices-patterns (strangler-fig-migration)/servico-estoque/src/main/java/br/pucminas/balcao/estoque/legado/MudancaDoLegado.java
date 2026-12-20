package br.pucminas.balcao.estoque.legado;

import br.pucminas.balcao.estoque.eventos.EventoInvalidoException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;

/** One row change as Debezium publishes it. The position in the log says which of two changes is newer. */
record MudancaDoLegado(JsonNode linha, boolean apagada, long posicao, Instant instante) {

    static MudancaDoLegado ler(ObjectMapper json, String mensagem) {
        try {
            JsonNode envelope = json.readTree(mensagem);
            boolean apagada = "d".equals(envelope.required("op").asText());
            return new MudancaDoLegado(envelope.required(apagada ? "before" : "after"), apagada,
                    envelope.required("source").required("lsn").asLong(),
                    Instant.ofEpochMilli(envelope.required("source").required("ts_ms").asLong()));
        } catch (JsonProcessingException | RuntimeException erro) {
            throw new EventoInvalidoException("Mudança do legado fora do formato.", erro);
        }
    }
}
