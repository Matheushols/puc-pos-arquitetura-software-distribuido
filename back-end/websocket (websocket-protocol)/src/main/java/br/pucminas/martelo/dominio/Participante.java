package br.pucminas.martelo.dominio;

import java.util.UUID;

/** A buyer as the auction floor sees them: no full name, no document. */
public record Participante(UUID compradorId, UUID usuarioId, String apelido) {
}
