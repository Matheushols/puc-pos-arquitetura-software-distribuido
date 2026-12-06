package br.pucminas.lastro.pipeline.filtros;

/** The file is not a statement the reader understands, or it carries a forbidden construct (XXE). */
public class ExtratoInvalidoException extends ExtratoRecusadoException {

    public ExtratoInvalidoException(String mensagem) {
        super(mensagem);
    }

    public ExtratoInvalidoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
