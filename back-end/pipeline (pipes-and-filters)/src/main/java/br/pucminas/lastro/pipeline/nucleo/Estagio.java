package br.pucminas.lastro.pipeline.nucleo;

import java.util.Optional;

/** A stage of the pipeline as the executor sees it: a wrapped filter with its pipes and counters. */
abstract sealed class Estagio {

    final MetricasFiltro metricas;

    Estagio(MetricasFiltro metricas) {
        this.metricas = metricas;
    }

    abstract void executar();

    String nome() {
        return metricas.filtro();
    }

    long cronometrar(Runnable trabalho) {
        long inicio = System.nanoTime();
        trabalho.run();
        long duracao = System.nanoTime() - inicio;
        metricas.somarDuracao(duracao);
        return duracao;
    }

    static final class DeProdutor<S> extends Estagio {

        private final Produtor<S> produtor;
        private final Cano<S> saida;
        private final SaidaContada<S> contador;

        DeProdutor(Produtor<S> produtor, MetricasFiltro metricas, Cano<S> saida, Cano<Desviado> desvio) {
            super(metricas);
            this.produtor = produtor;
            this.saida = saida;
            this.contador = new SaidaContada<>(saida, desvio, metricas);
        }

        @Override
        void executar() {
            cronometrar(() -> produtor.produzir(contador));
            saida.fechar();
        }
    }

    static final class DeFiltro<E, S> extends Estagio {

        private final Filtro<E, S> filtro;
        private final Cano<E> entrada;
        private final Cano<S> saida;
        private final SaidaContada<S> contador;

        DeFiltro(Filtro<E, S> filtro, MetricasFiltro metricas, Cano<E> entrada, Cano<S> saida, Cano<Desviado> desvio) {
            super(metricas);
            this.filtro = filtro;
            this.entrada = entrada;
            this.saida = saida;
            this.contador = new SaidaContada<>(saida, desvio, metricas);
        }

        @Override
        void executar() {
            Optional<E> item;
            while ((item = entrada.receber()).isPresent()) {
                E atual = item.get();
                metricas.contarEntrada();
                cronometrar(() -> filtro.processar(atual, contador));
            }
            cronometrar(() -> filtro.aoFinal(contador));
            saida.fechar();
        }
    }

    static final class DeConsumidor<E> extends Estagio {

        private final Consumidor<E> consumidor;
        private final Cano<E> entrada;

        DeConsumidor(Consumidor<E> consumidor, MetricasFiltro metricas, Cano<E> entrada) {
            super(metricas);
            this.consumidor = consumidor;
            this.entrada = entrada;
        }

        @Override
        void executar() {
            Optional<E> item;
            while ((item = entrada.receber()).isPresent()) {
                E atual = item.get();
                metricas.contarEntrada();
                cronometrar(() -> consumidor.consumir(atual));
            }
            cronometrar(consumidor::aoFinal);
        }
    }

    /** Counts every emission, drop and diversion of the stage it belongs to. */
    private record SaidaContada<S>(Cano<S> cano, Cano<Desviado> desvio, MetricasFiltro metricas) implements Saida<S> {

        @Override
        public void emitir(S item) {
            metricas.contarSaida();
            cano.enviar(item);
        }

        @Override
        public void descartar() {
            metricas.contarDescarte();
        }

        @Override
        public void desviar(Desviado item) {
            metricas.contarDescarte();
            if (desvio != null) {
                desvio.enviar(item);
            }
        }
    }
}
