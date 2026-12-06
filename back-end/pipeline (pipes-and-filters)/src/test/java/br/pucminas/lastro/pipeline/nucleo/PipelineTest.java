package br.pucminas.lastro.pipeline.nucleo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Timeout(10)
class PipelineTest {

    @Test
    void preservaAOrdemDaEntradaAteOConsumidor() {
        Coletor<String> coletor = new Coletor<>();

        Pipeline.comecandoPor(numerosAte(1_000))
                .depois(new Dobrar())
                .depois(new ParaTexto())
                .comCapacidadeDosCanos(4)
                .terminandoEm(coletor)
                .executar();

        assertThat(coletor.itens).containsExactlyElementsOf(
                IntStream.rangeClosed(1, 1_000).mapToObj(n -> "#" + n * 2).toList());
    }

    @Test
    void propagaOFimChamandoAoFinalDeCadaEtapaNaOrdem() {
        List<String> finais = new ArrayList<>();
        Filtro<Integer, Integer> acumulaAteOFim = new Filtro<>() {
            private int soma;

            @Override
            public void processar(Integer entrada, Saida<Integer> saida) {
                soma += entrada;
            }

            @Override
            public void aoFinal(Saida<Integer> saida) {
                finais.add("filtro");
                saida.emitir(soma);
            }
        };
        Coletor<Integer> coletor = new Coletor<>() {
            @Override
            public void aoFinal() {
                finais.add("consumidor");
            }
        };

        Pipeline.comecandoPor(numerosAte(10)).depois(acumulaAteOFim).terminandoEm(coletor).executar();

        assertThat(coletor.itens).containsExactly(55);
        assertThat(finais).containsExactly("filtro", "consumidor");
    }

    @Test
    void contaEntradasSaidasEDescartesDeCadaEtapa() {
        Coletor<Desviado> quarentena = new Coletor<>();
        Filtro<Integer, Integer> testador = new Filtro<>() {
            @Override
            public void processar(Integer entrada, Saida<Integer> saida) {
                if (entrada % 10 == 0) {
                    saida.desviar(new Rejeitado(entrada));
                } else if (entrada % 2 == 0) {
                    saida.descartar();
                } else {
                    saida.emitir(entrada);
                }
            }

            @Override
            public String nome() {
                return "Testador";
            }
        };

        List<MetricasFiltro> metricas = Pipeline.comecandoPor(numerosAte(100))
                .depois(testador)
                .desviandoPara(quarentena)
                .terminandoEm(new Coletor<Integer>())
                .executar();

        assertThat(metricas).extracting(MetricasFiltro::ordem, MetricasFiltro::filtro,
                        MetricasFiltro::entradas, MetricasFiltro::saidas, MetricasFiltro::descartes)
                .containsExactly(
                        tuple(1, "Numeros", 0, 100, 0),
                        tuple(2, "Testador", 100, 50, 50),
                        tuple(3, "Coletor", 50, 0, 0),
                        tuple(4, "Coletor", 10, 0, 0));
        assertThat(quarentena.itens).hasSize(10).allMatch(Rejeitado.class::isInstance);
    }

    @Test
    void oCanoCheioFazOProdutorEsperar() throws InterruptedException {
        CountDownLatch liberar = new CountDownLatch(1);
        AtomicInteger produzidos = new AtomicInteger();
        Produtor<Integer> rapido = saida -> IntStream.rangeClosed(1, 1_000).forEach(n -> {
            saida.emitir(n);
            produzidos.incrementAndGet();
        });
        Consumidor<Integer> travado = item -> aguardar(liberar);

        Thread execucao = Thread.ofVirtual().start(() ->
                Pipeline.comecandoPor(rapido).comCapacidadeDosCanos(2).terminandoEm(travado).executar());
        TimeUnit.MILLISECONDS.sleep(200);

        // Two items in the pipe, one in the consumer's hands and one blocked in put().
        assertThat(produzidos.get()).isLessThanOrEqualTo(4);
        liberar.countDown();
        execucao.join();
        assertThat(produzidos.get()).isEqualTo(1_000);
    }

    @Test
    void umErroFatalCancelaTodasAsEtapasENomeiaOFiltro() {
        AtomicBoolean consumidorTerminou = new AtomicBoolean();
        Filtro<Integer, Integer> quebraNa500 = new Filtro<>() {
            @Override
            public void processar(Integer entrada, Saida<Integer> saida) {
                if (entrada == 500) {
                    throw new IllegalStateException("inesperado");
                }
                saida.emitir(entrada);
            }

            @Override
            public String nome() {
                return "Quebradico";
            }
        };
        Coletor<Integer> coletor = new Coletor<>() {
            @Override
            public void aoFinal() {
                consumidorTerminou.set(true);
            }
        };

        Pipeline pipeline = Pipeline.comecandoPor(numerosAte(100_000)).depois(quebraNa500)
                .comCapacidadeDosCanos(8).terminandoEm(coletor);

        assertThatThrownBy(pipeline::executar)
                .isInstanceOf(FalhaNoPipeline.class)
                .hasRootCauseMessage("inesperado")
                .satisfies(erro -> assertThat(((FalhaNoPipeline) erro).filtro()).isEqualTo("Quebradico"));
        assertThat(consumidorTerminou).isFalse();
    }

    @Test
    void recusaCanoSemCapacidade() {
        assertThatThrownBy(() -> Pipeline.comecandoPor(numerosAte(1)).comCapacidadeDosCanos(0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Produtor<Integer> numerosAte(int limite) {
        return new Numeros(limite);
    }

    private static void aguardar(CountDownLatch trava) {
        try {
            trava.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private record Numeros(int limite) implements Produtor<Integer> {
        @Override
        public void produzir(Saida<Integer> saida) {
            IntStream.rangeClosed(1, limite).forEach(saida::emitir);
        }
    }

    private record Rejeitado(int valor) implements Desviado {
    }

    private static final class Dobrar implements Filtro<Integer, Integer> {
        @Override
        public void processar(Integer entrada, Saida<Integer> saida) {
            saida.emitir(entrada * 2);
        }
    }

    private static final class ParaTexto implements Filtro<Integer, String> {
        @Override
        public void processar(Integer entrada, Saida<String> saida) {
            saida.emitir("#" + entrada);
        }
    }

    private static class Coletor<T> implements Consumidor<T> {
        final List<T> itens = new ArrayList<>();

        @Override
        public void consumir(T item) {
            itens.add(item);
        }

        @Override
        public String nome() {
            return "Coletor";
        }
    }
}
