package br.pucminas.lastro.pipeline.nucleo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Typed assembly and execution of a pipeline. The output type of one stage is the input type of
 * the next, so wiring incompatible filters does not compile. Every stage runs on its own virtual
 * thread and the pipes are FIFO, so the order of the input is kept until the end.
 */
public final class Pipeline {

    public static final int CAPACIDADE_PADRAO = 256;

    private final List<Estagio> principais;
    private final Estagio desvio;
    private final Cano<Desviado> canoDesvio;

    private Pipeline(List<Estagio> principais, Estagio desvio, Cano<Desviado> canoDesvio) {
        this.principais = principais;
        this.desvio = desvio;
        this.canoDesvio = canoDesvio;
    }

    public static <S> Montagem<S> comecandoPor(Produtor<S> produtor) {
        return new Montagem<>(new Plano(produtor));
    }

    /**
     * Runs every stage and waits for all of them. If any stage throws, all threads are interrupted
     * and a {@link FalhaNoPipeline} naming the first failing stage is thrown.
     *
     * @return the counters of each stage, in pipeline order, the side channel last
     */
    public List<MetricasFiltro> executar() {
        List<Estagio> estagios = todosOsEstagios();
        List<Thread> threads = new ArrayList<>();
        AtomicReference<FalhaNoPipeline> falha = new AtomicReference<>();
        AtomicInteger principaisAtivos = new AtomicInteger(principais.size());

        for (Estagio estagio : estagios) {
            threads.add(Thread.ofVirtual().name("lastro-" + estagio.nome()).unstarted(() -> {
                try {
                    estagio.executar();
                    fecharDesvioSeForOUltimo(estagio, principaisAtivos);
                } catch (Throwable erro) {
                    if (falha.compareAndSet(null, new FalhaNoPipeline(estagio.nome(), erro))) {
                        threads.forEach(Thread::interrupt);
                    }
                }
            }));
        }
        threads.forEach(Thread::start);
        aguardar(threads);

        if (falha.get() != null) {
            throw falha.get();
        }
        return estagios.stream().map(estagio -> estagio.metricas).toList();
    }

    private List<Estagio> todosOsEstagios() {
        List<Estagio> estagios = new ArrayList<>(principais);
        if (desvio != null) {
            estagios.add(desvio);
        }
        return estagios;
    }

    /** The side channel is fed by many stages, so it closes when the last main stage ends. */
    private void fecharDesvioSeForOUltimo(Estagio estagio, AtomicInteger principaisAtivos) {
        if (estagio != desvio && principaisAtivos.decrementAndGet() == 0 && canoDesvio != null) {
            canoDesvio.fechar();
        }
    }

    private static void aguardar(List<Thread> threads) {
        try {
            for (Thread thread : threads) {
                thread.join();
            }
        } catch (InterruptedException e) {
            threads.forEach(Thread::interrupt);
            Thread.currentThread().interrupt();
            throw new PipelineInterrompido(e);
        }
    }

    /** Fluent, typed builder: {@code T} is the type flowing out of the last stage added. */
    public static final class Montagem<T> {

        private final Plano plano;

        private Montagem(Plano plano) {
            this.plano = plano;
        }

        public <S> Montagem<S> depois(Filtro<? super T, S> filtro) {
            plano.etapas.add(filtro);
            return new Montagem<>(plano);
        }

        /** Where diverted items go. Without it they are only counted. */
        public Montagem<T> desviandoPara(Consumidor<Desviado> consumidor) {
            plano.desvio = consumidor;
            return this;
        }

        public Montagem<T> comCapacidadeDosCanos(int capacidade) {
            if (capacidade < 1) {
                throw new IllegalArgumentException("A capacidade do cano deve ser positiva");
            }
            plano.capacidade = capacidade;
            return this;
        }

        public Pipeline terminandoEm(Consumidor<? super T> consumidor) {
            return plano.montar(consumidor);
        }
    }

    /** Untyped list of stages; type safety is guaranteed by {@link Montagem}. */
    private static final class Plano {

        private final List<Object> etapas = new ArrayList<>();
        private Consumidor<Desviado> desvio;
        private int capacidade = CAPACIDADE_PADRAO;

        private Plano(Produtor<?> produtor) {
            etapas.add(produtor);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        private Pipeline montar(Consumidor consumidor) {
            Cano<Desviado> canoDesvio = desvio == null ? null : new Cano<>(capacidade);
            List<Estagio> estagios = new ArrayList<>();
            Cano entrada = null;
            int ordem = 1;
            for (Object etapa : etapas) {
                Cano saida = new Cano<>(capacidade);
                if (etapa instanceof Produtor produtor) {
                    estagios.add(new Estagio.DeProdutor(produtor, metricas(ordem++, produtor.nome()), saida, canoDesvio));
                } else {
                    Filtro filtro = (Filtro) etapa;
                    estagios.add(new Estagio.DeFiltro(filtro, metricas(ordem++, filtro.nome()), entrada, saida, canoDesvio));
                }
                entrada = saida;
            }
            estagios.add(new Estagio.DeConsumidor(consumidor, metricas(ordem++, consumidor.nome()), entrada));
            Estagio estagioDesvio = desvio == null ? null
                    : new Estagio.DeConsumidor<>(desvio, metricas(ordem, desvio.nome()), canoDesvio);
            return new Pipeline(estagios, estagioDesvio, canoDesvio);
        }

        private static MetricasFiltro metricas(int ordem, String nome) {
            return new MetricasFiltro(ordem, nome);
        }
    }
}
