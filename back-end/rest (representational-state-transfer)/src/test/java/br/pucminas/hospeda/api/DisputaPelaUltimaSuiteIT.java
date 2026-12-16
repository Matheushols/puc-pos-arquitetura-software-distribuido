package br.pucminas.hospeda.api;

import br.pucminas.hospeda.ClienteDaApi;
import br.pucminas.hospeda.TesteDeIntegracao;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * T05 and section 13.1 (consistency scenario): 1,000 simultaneous bookings for the one suite left on the holiday.
 * The single UPDATE of section 10.4 and the CHECK of the table let exactly one through.
 */
class DisputaPelaUltimaSuiteIT extends TesteDeIntegracao {

    private static final int DISPUTAS = 1_000;

    @Test
    void t05MilReservasSimultaneasParaUmaUnidade() throws Exception {
        List<ClienteDaApi> parceiros = List.of(viajeMinas, reservaJa, rotaTurismo);
        String pedido = pedidoDeReserva("SUI", "2027-05-27", "2027-05-30");
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Integer>> respostas = new ArrayList<>();

        try (ExecutorService threads = Executors.newFixedThreadPool(64)) {
            for (int i = 0; i < DISPUTAS; i++) {
                ClienteDaApi parceiro = parceiros.get(i % parceiros.size());
                respostas.add(threads.submit(() -> {
                    largada.await();
                    return parceiro.postIdempotente("/v1/reservas", pedido).status();
                }));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<Integer> resposta : respostas) {
                status.add(resposta.get());
            }
            Map<Integer, Long> porStatus = status.stream()
                    .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

            assertThat(porStatus).containsExactlyInAnyOrderEntriesOf(Map.of(201, 1L, 409, (long) DISPUTAS - 1));
        }
        assertThat(jdbc.sql("SELECT count(*) FROM reserva WHERE tipo = 'SUI'").query(Integer.class).single()).isOne();
        for (String noite : List.of("2027-05-27", "2027-05-28", "2027-05-29")) {
            assertThat(vendidos("SUI", noite)).isEqualTo(2);
        }
    }
}
