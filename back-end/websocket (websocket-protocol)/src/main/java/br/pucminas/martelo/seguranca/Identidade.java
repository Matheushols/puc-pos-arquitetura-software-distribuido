package br.pucminas.martelo.seguranca;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Who is on the other side of a connection, and until when their login is valid. */
public record Identidade(UUID usuarioId, Set<String> papeis, Instant expiraEm) {

    public static final String LEILOEIRO = "leiloeiro";
    public static final String OPERADOR = "operador";

    public boolean tem(String papel) {
        return papeis.contains(papel);
    }
}
