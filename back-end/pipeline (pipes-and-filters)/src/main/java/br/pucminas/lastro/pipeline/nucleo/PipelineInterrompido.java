package br.pucminas.lastro.pipeline.nucleo;

/** Raised inside a stage when the executor cancels the pipeline while the stage waits on a pipe. */
public class PipelineInterrompido extends RuntimeException {

    PipelineInterrompido(InterruptedException causa) {
        super("Pipeline cancelado", causa);
    }
}
