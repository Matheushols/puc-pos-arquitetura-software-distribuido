package br.pucminas.volta.mensageria.dlq;

import java.time.Instant;
import java.util.UUID;

/** One event a consumer gave up on, with what is needed to understand and resend it (RF13). */
public record EventoNaDlq(long offset, UUID eventoId, String tipo, String chave, String topicoOriginal,
                          String consumidor, String erro, Instant enviadoParaDlqEm) {
}
