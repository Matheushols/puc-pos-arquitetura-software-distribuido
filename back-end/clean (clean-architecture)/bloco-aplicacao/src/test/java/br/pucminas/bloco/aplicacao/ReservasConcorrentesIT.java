package br.pucminas.bloco.aplicacao;

import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;

/**
 * T14: the 302 and the 1101 ask for the party room on the same Saturday at the same instant. The partial unique
 * index decides: one 201, one 409, one confirmed booking and one fee.
 */
class ReservasConcorrentesIT extends TesteDeIntegracao {

    @Autowired
    private JdbcClient jdbc;

    @RepeatedTest(5)
    void t14DuasFamiliasNoMesmoInstante() throws Exception {
        relogio.irPara("2027-01-05T10:00");
        String do302 = unidade("302");
        String do1101 = unidade("1101");
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService familias = Executors.newFixedThreadPool(2);
        try {
            List<Future<Resposta>> respostas = new ArrayList<>();
            for (String[] familia : List.of(new String[]{do302, "302"}, new String[]{do1101, "1101"})) {
                Callable<Resposta> pedido = () -> {
                    largada.await();
                    return api(POST, "/api/v1/unidades/" + familia[0] + "/reservas", morador(familia[1]),
                            Map.of("area", "salao", "dia", "2027-01-16"));
                };
                respostas.add(familias.submit(pedido));
            }
            largada.countDown();

            List<Integer> status = new ArrayList<>();
            for (Future<Resposta> resposta : respostas) status.add(resposta.get().status());
            assertThat(status).containsExactlyInAnyOrder(201, 409);
        } finally {
            familias.shutdownNow();
        }
        assertThat(jdbc.sql("select count(*) from reserva where dia = date '2027-01-16' and status = 'CONFIRMADA'")
                .query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("select count(*) from item_adicional where reserva_id is not null")
                .query(Long.class).single()).isEqualTo(1);
    }
}
