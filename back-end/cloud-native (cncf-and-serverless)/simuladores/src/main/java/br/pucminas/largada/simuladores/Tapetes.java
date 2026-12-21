package br.pucminas.largada.simuladores;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Race day (section 18.4): the gun, then every mat sending its readings as the runners pass, with the race clock
 * accelerated. Each passage is read one to three times within four seconds (T04), and 2% of the runners skip an
 * intermediate checkpoint (T05).
 */
final class Tapetes {

    private static final int LOTE = 500;
    private static final double PULA_PONTO = 0.02;

    private final Ambiente ambiente;
    private final Api api;
    private final Random sorte = new Random(18);

    Tapetes(Ambiente ambiente) {
        this.ambiente = ambiente;
        this.api = new Api(ambiente.entrada());
    }

    record Ponto(String codigo, int ordem, int distanciaM) {
    }

    record Leitura(String chip, Instant instante) {
    }

    void correr() throws Exception {
        UUID provaId = api.prova(ambiente.provaId());
        JsonNode prova = api.get("/api/provas/" + provaId);
        List<Ponto> pontos = new ArrayList<>();
        prova.path("pontos").forEach(p -> pontos.add(new Ponto(p.path("codigo").asText(), p.path("ordem").asInt(),
                p.path("distanciaM").asInt())));
        pontos.sort(Comparator.comparingInt(Ponto::ordem));
        List<Integer> numeros = numeros(prova.path("categorias"), ambiente.corredores());

        Instant tiro = Instant.now();
        api.post("/api/resultados/provas/" + provaId + "/largada", Map.of("instante", tiro), ambiente.chaveCronometrista());
        Map<String, List<Leitura>> porTapete = passagens(provaId, tiro, pontos, numeros);
        long total = porTapete.values().stream().mapToLong(List::size).sum();
        System.out.printf("Tiro as %s: %d corredores, %d leituras em %d tapetes, relogio %.0fx%n", tiro, numeros.size(),
                total, pontos.size(), ambiente.aceleracao());

        try (ExecutorService tapetes = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> envios = new ArrayList<>();
            porTapete.forEach((ponto, leituras) -> envios.add(tapetes.submit(() -> {
                transmitir(provaId, ponto, leituras, tiro);
                return null;
            })));
            for (Future<?> envio : envios) {
                envio.get();
            }
        }
        System.out.println("Todos os tapetes transmitiram.");
    }

    /** The first numbers of each category, in turn, so every category has runners. */
    static List<Integer> numeros(JsonNode categorias, int quantos) {
        List<Integer> numeros = new ArrayList<>();
        for (int i = 0; numeros.size() < quantos; i++) {
            boolean algum = false;
            for (JsonNode c : categorias) {
                int numero = c.path("peitoDe").asInt() + i;
                if (numero <= c.path("peitoAte").asInt() && numeros.size() < quantos) {
                    numeros.add(numero);
                    algum = true;
                }
            }
            if (!algum) {
                break;
            }
        }
        return numeros;
    }

    /** The chip printed on the bib, as Inscrições assigns it. */
    static String chip(UUID provaId, int numero) {
        return "%s-%05d".formatted(provaId.toString().substring(0, 8).toUpperCase(Locale.ROOT), numero);
    }

    private Map<String, List<Leitura>> passagens(UUID provaId, Instant tiro, List<Ponto> pontos, List<Integer> numeros) {
        Map<String, List<Leitura>> porTapete = new TreeMap<>();
        pontos.forEach(p -> porTapete.put(p.codigo(), new ArrayList<>()));
        for (int numero : numeros) {
            String chip = chip(provaId, numero);
            double ritmo = 240 + sorte.nextDouble() * 240;
            double atrasoNaLargada = sorte.nextDouble() * 120;
            int pulado = pontos.size() > 2 && sorte.nextDouble() < PULA_PONTO ? 1 + sorte.nextInt(pontos.size() - 2) : -1;
            for (int i = 0; i < pontos.size(); i++) {
                if (i == pulado) {
                    continue;
                }
                double segundos = atrasoNaLargada + pontos.get(i).distanciaM() / 1000.0 * ritmo * (0.97 + sorte.nextDouble() * 0.06);
                Instant passagem = tiro.plusMillis((long) (segundos * 1000));
                int vezes = 1 + sorte.nextInt(3);
                for (int v = 0; v < vezes; v++) {
                    porTapete.get(pontos.get(i).codigo()).add(new Leitura(chip, passagem.plusMillis(v == 0 ? 0 : sorte.nextInt(4000))));
                }
            }
        }
        porTapete.values().forEach(l -> l.sort(Comparator.comparing(Leitura::instante)));
        return porTapete;
    }

    /** Sends, once a second, what the mat read up to the race clock; a real mat also sends in small batches. */
    private void transmitir(UUID provaId, String ponto, List<Leitura> leituras, Instant tiro) throws Exception {
        Instant inicioReal = Instant.now();
        int enviadas = 0;
        while (enviadas < leituras.size()) {
            Duration decorrido = Duration.between(inicioReal, Instant.now());
            Instant relogioDaProva = tiro.plusMillis((long) (decorrido.toMillis() * ambiente.aceleracao()));
            int ate = enviadas;
            while (ate < leituras.size() && !leituras.get(ate).instante().isAfter(relogioDaProva)) {
                ate++;
            }
            for (int inicio = enviadas; inicio < ate; inicio += LOTE) {
                List<Map<String, Object>> lote = leituras.subList(inicio, Math.min(ate, inicio + LOTE)).stream()
                        .map(l -> Map.<String, Object>of("chip", l.chip(), "instante", l.instante())).toList();
                api.post("/api/cronometragem/leituras", Map.of("provaId", provaId, "ponto", ponto,
                        "tapeteId", "tapete-" + ponto, "leituras", lote), ambiente.chaveCronometrista());
            }
            enviadas = ate;
            Thread.sleep(1000);
        }
        System.out.printf("Tapete %s: %d leituras%n", ponto, leituras.size());
    }
}
