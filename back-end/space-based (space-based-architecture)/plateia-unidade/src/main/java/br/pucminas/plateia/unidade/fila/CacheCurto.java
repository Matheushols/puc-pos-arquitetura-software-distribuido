package br.pucminas.plateia.unidade.fila;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Keeps a value for a short while in this unit. 97% of the peak load is people polling the queue (15.2): they can
 * read a figure that is one second old instead of asking the partition owner every time.
 */
final class CacheCurto<V> {

    private record Valor<V>(V valor, long ate) {
    }

    private final Map<String, Valor<V>> valores = new ConcurrentHashMap<>();
    private final Duration validade;
    private final Clock relogio;

    CacheCurto(Duration validade, Clock relogio) {
        this.validade = validade;
        this.relogio = relogio;
    }

    V obter(String chave, Function<String, V> carregar) {
        long agora = relogio.millis();
        Valor<V> atual = valores.get(chave);
        if (atual != null && atual.ate() > agora) {
            return atual.valor();
        }
        V novo = carregar.apply(chave);
        valores.put(chave, new Valor<>(novo, agora + validade.toMillis()));
        return novo;
    }

    void esquecer() {
        valores.clear();
    }
}
