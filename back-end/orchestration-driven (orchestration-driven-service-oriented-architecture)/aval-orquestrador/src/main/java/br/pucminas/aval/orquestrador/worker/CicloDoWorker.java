package br.pucminas.aval.orquestrador.worker;

import io.temporal.worker.WorkerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import java.util.concurrent.TimeUnit;

/** Starts polling once the context is up and stops gracefully: running activities finish before the process exits. */
class CicloDoWorker implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(CicloDoWorker.class);

    private final WorkerFactory fabrica;
    private volatile boolean rodando;

    CicloDoWorker(WorkerFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public void start() {
        fabrica.start();
        rodando = true;
        LOG.info("Worker do Temporal buscando tarefas");
    }

    @Override
    public void stop() {
        fabrica.shutdown();
        fabrica.awaitTermination(20, TimeUnit.SECONDS);
        rodando = false;
    }

    @Override
    public boolean isRunning() {
        return rodando;
    }
}
