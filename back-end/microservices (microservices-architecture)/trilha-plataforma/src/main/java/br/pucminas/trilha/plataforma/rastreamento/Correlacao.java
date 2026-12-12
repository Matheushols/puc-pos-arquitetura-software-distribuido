package br.pucminas.trilha.plataforma.rastreamento;

import java.util.UUID;

/**
 * The correlation id of the work in progress: the one of the event being consumed, or of the HTTP request.
 * Every event published meanwhile carries it, so a whole saga shares one id (section 9.4).
 */
public final class Correlacao {

    public static final String CABECALHO = "X-Correlacao-Id";

    private static final ThreadLocal<UUID> ATUAL = new ThreadLocal<>();

    private Correlacao() {
    }

    /** The current id, or a new one when nothing started this work (a scheduled job, for instance). */
    public static UUID atual() {
        UUID id = ATUAL.get();
        return id != null ? id : UUID.randomUUID();
    }

    public static void definir(UUID id) {
        ATUAL.set(id);
    }

    public static void limpar() {
        ATUAL.remove();
    }
}
