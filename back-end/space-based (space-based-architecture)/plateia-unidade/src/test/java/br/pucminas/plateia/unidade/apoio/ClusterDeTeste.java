package br.pucminas.plateia.unidade.apoio;

import br.pucminas.plateia.unidade.bomba.PublicadorEmMemoria;
import br.pucminas.plateia.unidade.grade.ConfiguracaoGrade;
import br.pucminas.plateia.unidade.grade.PropriedadesGrade;
import com.hazelcast.core.Hazelcast;
import com.hazelcast.core.HazelcastInstance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

/**
 * Section 19.9: a real Hazelcast cluster inside the test process, so partitions, backups and member loss are tested
 * without containers. Each cluster gets its own name, so leftovers of another test never join it.
 */
public final class ClusterDeTeste implements AutoCloseable {

    private static final int PORTA = 5801;

    public final RelogioDeTeste relogio = new RelogioDeTeste(Instant.parse("2026-12-12T12:59:00Z"));
    public final PublicadorEmMemoria bomba = new PublicadorEmMemoria();
    public final List<Unidade> unidades;

    private ClusterDeTeste(int membros) {
        List<String> enderecos = IntStream.range(0, membros + 2).mapToObj(i -> "127.0.0.1:" + (PORTA + i)).toList();
        PropriedadesGrade propriedades = new PropriedadesGrade("plateia-teste-" + UUID.randomUUID(), "tcp",
                enderecos, PORTA);
        List<CompletableFuture<HazelcastInstance>> partidas = IntStream.range(0, membros)
                .mapToObj(i -> CompletableFuture.supplyAsync(
                        () -> Hazelcast.newHazelcastInstance(ConfiguracaoGrade.criar(propriedades))))
                .toList();
        this.unidades = partidas.stream().map(CompletableFuture::join)
                .map(membro -> new Unidade(membro, bomba, relogio))
                .toList();
        unidades.getFirst().grade.marcarPronta();
    }

    public static ClusterDeTeste iniciar(int membros) {
        return new ClusterDeTeste(membros);
    }

    /** ReplicatedMap copies are asynchronous: waits until every running unit sees the show. */
    public void esperarReplicacao(String showId) {
        long limite = System.currentTimeMillis() + 10_000;
        while (unidades.stream().filter(u -> u.hazelcast.getLifecycleService().isRunning())
                .anyMatch(u -> u.grade.show(showId).isEmpty() || u.grade.setoresDo(showId).size() < 3)) {
            if (System.currentTimeMillis() > limite) {
                throw new AssertionError("Show não replicado: " + showId);
            }
            Thread.onSpinWait();
        }
    }

    public Unidade unidade(int indice) {
        return unidades.get(indice);
    }

    @Override
    public void close() {
        unidades.forEach(unidade -> {
            if (unidade.hazelcast.getLifecycleService().isRunning()) {
                unidade.hazelcast.getLifecycleService().terminate();
            }
        });
    }
}
