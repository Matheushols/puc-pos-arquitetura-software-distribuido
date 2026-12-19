package br.pucminas.garagem.interacoes.eventos;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import reactor.core.Disposable;

/** Open subscriptions by user. The same user may have several, one per device. */
final class Assinantes<T> {

    private final Map<UUID, Set<Consumer<T>>> porUsuario = new ConcurrentHashMap<>();

    Disposable registrar(UUID usuario, Consumer<T> destino) {
        porUsuario.compute(usuario, (id, destinos) -> {
            Set<Consumer<T>> atuais = destinos == null ? ConcurrentHashMap.newKeySet() : destinos;
            atuais.add(destino);
            return atuais;
        });
        return () -> porUsuario.computeIfPresent(usuario, (id, destinos) -> {
            destinos.remove(destino);
            return destinos.isEmpty() ? null : destinos;
        });
    }

    /** @return whether someone was there to receive it */
    boolean entregar(UUID usuario, T mensagem) {
        Set<Consumer<T>> destinos = porUsuario.getOrDefault(usuario, Set.of());
        destinos.forEach(destino -> destino.accept(mensagem));
        return !destinos.isEmpty();
    }
}
