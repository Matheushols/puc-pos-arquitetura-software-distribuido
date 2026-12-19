package br.pucminas.martelo.tempo_real.protocolo;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Section 8.1. {@code seq} is only present in public events of a lot and in its state. */
@JsonInclude(JsonInclude.Include.NON_NULL)
record Envelope(String tipo, String leilao, Integer lote, Long seq, Object dados) {
}
