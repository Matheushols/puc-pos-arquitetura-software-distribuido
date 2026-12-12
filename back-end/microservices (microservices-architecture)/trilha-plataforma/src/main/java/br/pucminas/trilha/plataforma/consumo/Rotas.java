package br.pucminas.trilha.plataforma.consumo;

import br.pucminas.trilha.plataforma.eventos.Envelope;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Which event types a consumer reacts to, read into which of its own classes. Types not listed are skipped: a topic
 * carries events the consumer does not care about, including events created after it was written.
 */
public final class Rotas {

    private final String consumidor;
    private final Map<String, Rota<?>> porTipo = new HashMap<>();

    private Rotas(String consumidor) {
        this.consumidor = consumidor;
    }

    /** @param consumidor short name used in the processed-events table */
    public static Rotas doConsumidor(String consumidor) {
        return new Rotas(consumidor);
    }

    /** The type name is the simple name of the class, as in the contract. */
    public <T> Rotas quando(Class<T> classe, Manipulador<T> manipulador) {
        porTipo.put(classe.getSimpleName(), new Rota<>(classe, manipulador));
        return this;
    }

    public <T> Rotas quando(Class<T> classe, Consumer<T> efeito) {
        return quando(classe, (dados, envelope) -> efeito.accept(dados));
    }

    public String consumidor() {
        return consumidor;
    }

    Optional<Rota<?>> para(String tipo) {
        return Optional.ofNullable(porTipo.get(tipo));
    }

    record Rota<T>(Class<T> classe, Manipulador<T> manipulador) {

        void aplicar(Envelope envelope) {
            manipulador.aplicar(envelope.dadosComo(classe), envelope);
        }
    }
}
