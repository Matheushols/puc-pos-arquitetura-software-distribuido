package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.unidade.apoio.Cenario;
import br.pucminas.plateia.unidade.apoio.ClusterDeTeste;
import br.pucminas.plateia.unidade.apoio.Cpfs;
import br.pucminas.plateia.unidade.apoio.Unidade;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static br.pucminas.plateia.modelo.TipoIngresso.INTEIRA;
import static br.pucminas.plateia.unidade.apoio.Cenario.item;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 6.1, availability scenario and 15.8: one of three units falls in the middle of the reservations. */
class QuedaDeUnidadeTest {

    @Test
    void t16_derrubarUmaDeTresUnidadesDuranteAsReservas() throws Exception {
        try (ClusterDeTeste cluster = ClusterDeTeste.iniciar(3)) {
            Cenario cenario = Cenario.aberto(cluster);
            List<String> lugares = new ArrayList<>();
            for (int fila = 1; fila <= 10; fila++) {
                for (int numero = 1; numero <= 30; numero++) {
                    lugares.add(cenario.lugarCi("C-" + fila, numero));
                }
            }
            List<Reserva> confirmadas = Collections.synchronizedList(new ArrayList<>());

            try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
                List<Future<?>> pedidos = new ArrayList<>();
                for (int i = 0; i < lugares.size(); i++) {
                    int n = i;
                    pedidos.add(threads.submit(() -> {
                        Unidade unidade = cluster.unidade(n % 2);
                        confirmadas.add(comNovasTentativas(() -> unidade.reservas.reservarItens("R-" + n,
                                cenario.showId, cenario.pedido(cenario.cadeiraInferior,
                                        item(lugares.get(n), INTEIRA, Cpfs.numero(n))))));
                        return null;
                    }));
                    if (i == lugares.size() / 3) {
                        cluster.unidade(2).hazelcast.getLifecycleService().terminate();
                    }
                }
                for (Future<?> pedido : pedidos) {
                    pedido.get();
                }
            }

            Unidade sobrevivente = cluster.unidade(0);
            assertThat(confirmadas).hasSize(lugares.size());
            Map<String, Lugar> naGrade = sobrevivente.grade.lugares().getAll(new java.util.HashSet<>(lugares));
            assertThat(naGrade.values()).allMatch(lugar -> lugar.estado() == EstadoLugar.RESERVADO);
            Map<String, String> donoDeCadaLugar = confirmadas.stream()
                    .collect(Collectors.toMap(r -> r.lugares().getFirst(), Reserva::reservaId));
            assertThat(donoDeCadaLugar).hasSize(lugares.size());
            naGrade.forEach((id, lugar) -> assertThat(lugar.reservaId()).isEqualTo(donoDeCadaLugar.get(id)));
            assertThat(sobrevivente.grade.reservas().size()).isEqualTo(lugares.size());
            assertThat(sobrevivente.grade.contadores().get(cenario.cadeiraInferior).reservados())
                    .isEqualTo(lugares.size());
        }
    }

    /** The app's behaviour (10.2): an error from the fallen unit is retried with the same reservation id. */
    private static Reserva comNovasTentativas(java.util.function.Supplier<Reserva> reservar) {
        RuntimeException ultima = null;
        for (int tentativa = 0; tentativa < 5; tentativa++) {
            try {
                return reservar.get();
            } catch (com.hazelcast.core.HazelcastException e) {
                ultima = e;
            }
        }
        throw ultima;
    }
}
