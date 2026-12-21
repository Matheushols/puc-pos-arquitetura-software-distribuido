package br.pucminas.largada.receptor;

import java.time.Instant;
import java.util.UUID;

/** The message of the stream LEITURAS, read by the processor. */
public record Leitura(UUID provaId, String chip, String ponto, Instant instante, String tapeteId, Instant recebidaEm) {

    /** The same reading sent twice by a mat (a repeated batch) gets the same id, and JetStream keeps one. */
    String id() {
        return provaId + ":" + ponto + ":" + chip + ":" + instante.toEpochMilli();
    }

    String assunto() {
        return "leituras." + provaId + "." + ponto;
    }
}
