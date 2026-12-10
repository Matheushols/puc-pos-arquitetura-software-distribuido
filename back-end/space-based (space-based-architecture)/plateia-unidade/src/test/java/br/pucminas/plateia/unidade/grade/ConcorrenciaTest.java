package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.CotaShow;
import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.unidade.apoio.Cenario;
import br.pucminas.plateia.unidade.apoio.ClusterDeTeste;
import br.pucminas.plateia.unidade.apoio.Cpfs;
import br.pucminas.plateia.unidade.erro.ErroNegocio;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static br.pucminas.plateia.modelo.TipoIngresso.INTEIRA;
import static br.pucminas.plateia.unidade.apoio.Cenario.item;
import static org.assertj.core.api.Assertions.assertThat;

/** Section 6.1, correction scenario: zero seats sold twice, with requests spread over three units. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConcorrenciaTest {

    private ClusterDeTeste cluster;

    @BeforeAll
    void iniciar() {
        cluster = ClusterDeTeste.iniciar(3);
    }

    @AfterAll
    void parar() {
        cluster.close();
    }

    @Test
    void t05_dezMilThreadsDisputandoUmLugar() throws Exception {
        Cenario cenario = Cenario.aberto(cluster);
        String lugar = cenario.lugarCi("C-12", 18);
        AtomicInteger sucessos = new AtomicInteger();
        AtomicInteger conflitos = new AtomicInteger();
        CountDownLatch largada = new CountDownLatch(1);

        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> pedidos = new ArrayList<>();
            for (int i = 0; i < 10_000; i++) {
                int n = i;
                pedidos.add(threads.submit(() -> {
                    largada.await();
                    try {
                        cluster.unidade(n % 3).reservas.reservarItens("R-" + n, cenario.showId,
                                cenario.pedido(cenario.cadeiraInferior, item(lugar, INTEIRA, Cpfs.numero(n))));
                        sucessos.incrementAndGet();
                    } catch (ErroNegocio e) {
                        if (e.status().value() == 409) {
                            conflitos.incrementAndGet();
                        }
                    }
                    return null;
                }));
            }
            largada.countDown();
            for (Future<?> pedido : pedidos) {
                pedido.get();
            }
        }

        assertThat(sucessos).hasValue(1);
        assertThat(conflitos).hasValue(9_999);
        assertThat(cluster.unidade(0).grade.lugares().get(lugar).estado()).isEqualTo(EstadoLugar.RESERVADO);
        assertThat(cluster.unidade(1).grade.contadores().get(cenario.cadeiraInferior).reservados()).isEqualTo(1);
        assertThat(cluster.unidade(2).grade.cotasCpf().size()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void t06_vinteEQuatroMilEDezMeiasEmParalelo() throws Exception {
        String showId = "cota-meia-t06";
        cluster.unidade(0).grade.cotas().set(showId, new CotaShow(showId, 0, 24_000));
        AtomicInteger aceitas = new AtomicInteger();

        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> pedidos = new ArrayList<>();
            for (int i = 0; i < 24_010; i++) {
                int n = i;
                pedidos.add(threads.submit(() -> {
                    if (cluster.unidade(n % 3).grade.cotas().executeOnKey(showId, new AjustarCotaMeiaProcessor(1))) {
                        aceitas.incrementAndGet();
                    }
                    return null;
                }));
            }
            for (Future<?> pedido : pedidos) {
                pedido.get();
            }
        }

        assertThat(aceitas).hasValue(24_000);
        assertThat(cluster.unidade(2).grade.cotas().get(showId).meiasUsadas()).isEqualTo(24_000);
    }
}
