package br.pucminas.volta.mensageria.consumo;

import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.TipoEvento;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Which event types a consumer reacts to, and how. Types not listed here are skipped: a topic may carry
 * events the consumer does not care about, including events created after it was written.
 */
public final class Rotas {

    private final String consumidor;
    private final Map<String, Manipulador<? extends Evento>> porTipo = new HashMap<>();

    private Rotas(String consumidor) {
        this.consumidor = consumidor;
    }

    /** @param consumidor short name used in the processed-events table and in the Redis keys ({@code evt:<name>:<id>}) */
    public static Rotas doConsumidor(String consumidor) {
        return new Rotas(consumidor);
    }

    public <T extends Evento> Rotas quando(Class<T> tipo, Manipulador<T> manipulador) {
        porTipo.put(nomeNoCatalogo(tipo), manipulador);
        return this;
    }

    public String consumidor() {
        return consumidor;
    }

    @SuppressWarnings("unchecked")
    Optional<Manipulador<Evento>> para(String tipo) {
        return Optional.ofNullable((Manipulador<Evento>) porTipo.get(tipo));
    }

    private static String nomeNoCatalogo(Class<? extends Evento> classe) {
        return Arrays.stream(TipoEvento.values())
                .filter(tipo -> tipo.classe().equals(classe))
                .map(TipoEvento::name)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(classe.getSimpleName() + " não está no catálogo."));
    }
}
