package br.pucminas.lastro.pipeline.filtros;

/** The file cannot enter the pipeline at all; raised before the first entry is emitted. */
public abstract class ExtratoRecusadoException extends RuntimeException {

    protected ExtratoRecusadoException(String mensagem) {
        super(mensagem);
    }

    protected ExtratoRecusadoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
