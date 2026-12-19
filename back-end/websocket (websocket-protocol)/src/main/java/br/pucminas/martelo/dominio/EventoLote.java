package br.pucminas.martelo.dominio;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** {@code dados} is public. {@code reservado} only ever reaches the connections of its recipient. */
public record EventoLote(long sequencia, TipoEvento tipo, Instant instante, Map<String, Object> dados,
                         Reservado reservado) {

    public record Reservado(UUID usuarioId, Map<String, Object> dados) {
    }
}
