package br.pucminas.martelo.simulador;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;

import com.fasterxml.jackson.databind.JsonNode;

/** What the clients saw. The delay goes from the instant in which the server accepted the bid to the arrival. */
final class Relatorio {

    private final ConcurrentLinkedQueue<Integer> atrasosMs = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<Integer> voltasMs = new ConcurrentLinkedQueue<>();
    private final Map<Integer, LongAdder> quedas = new ConcurrentHashMap<>();
    private final LongAdder aoVivo = new LongAdder();
    private final LongAdder recuperados = new LongAdder();
    private final LongAdder repetidas = new LongAdder();
    private final LongAdder buracos = new LongAdder();
    private final LongAdder falhas = new LongAdder();
    private final AtomicReference<String> ultimaFalha = new AtomicReference<>("");

    void evento(JsonNode mensagem, boolean recuperado) {
        if (recuperado) {
            recuperados.increment();
            return;
        }
        aoVivo.increment();
        if (mensagem.path("tipo").asText().equals("LANCE_ACEITO")) {
            Instant aceito = Instant.parse(mensagem.at("/dados/instante").asText());
            atrasosMs.add((int) Duration.between(aceito, Instant.now()).toMillis());
        }
    }

    void repetida() {
        repetidas.increment();
    }

    void buraco() {
        buracos.increment();
    }

    void caiu(int codigo) {
        quedas.computeIfAbsent(codigo, novo -> new LongAdder()).increment();
    }

    void reconectou(Duration depoisDe) {
        voltasMs.add((int) depoisDe.toMillis());
    }

    void falhaAoConectar(RuntimeException erro) {
        falhas.increment();
        ultimaFalha.set(String.valueOf(erro.getMessage()));
    }

    int percentilDoAtraso(double percentil) {
        return percentil(atrasosMs, percentil);
    }

    int percentilDaVolta(double percentil) {
        return percentil(voltasMs, percentil);
    }

    /** Zero when nothing was measured. */
    static int percentil(Iterable<Integer> valores, double percentil) {
        int[] ordenados = java.util.stream.StreamSupport.stream(valores.spliterator(), false)
                .mapToInt(Integer::intValue).toArray();
        Arrays.sort(ordenados);
        return ordenados.length == 0 ? 0
                : ordenados[(int) Math.ceil(percentil / 100 * ordenados.length) - 1];
    }

    long reconexoes() {
        return voltasMs.size();
    }

    long entregas() {
        return aoVivo.sum();
    }

    String resumo() {
        return ("entregas ao vivo=%d atraso p50=%d ms p95=%d ms p99=%d ms | quedas=%s reconectou=%d p95=%d ms "
                + "| recuperados=%d buraco=%d repetidas=%d falhas ao conectar=%d %s").formatted(aoVivo.sum(),
                percentilDoAtraso(50), percentilDoAtraso(95), percentilDoAtraso(99), new TreeMap<>(quedas),
                voltasMs.size(), percentilDaVolta(95), recuperados.sum(), buracos.sum(), repetidas.sum(),
                falhas.sum(), ultimaFalha.get());
    }
}
