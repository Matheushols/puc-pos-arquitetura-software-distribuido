package br.pucminas.largada.processador;

import java.time.Instant;
import java.util.UUID;

/** A message of the stream LEITURAS, as the receiver publishes it. */
record Leitura(UUID provaId, String chip, String ponto, Instant instante, String tapeteId, Instant recebidaEm) {
}
