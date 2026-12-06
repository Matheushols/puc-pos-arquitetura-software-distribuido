package br.pucminas.lastro.pipeline.nucleo;

/** A stage threw an unexpected exception; the whole pipeline was cancelled. */
public class FalhaNoPipeline extends RuntimeException {

    private final String filtro;

    public FalhaNoPipeline(String filtro, Throwable causa) {
        super("Falha no filtro " + filtro, causa);
        this.filtro = filtro;
    }

    public String filtro() {
        return filtro;
    }
}
