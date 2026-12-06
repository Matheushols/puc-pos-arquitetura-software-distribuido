package br.pucminas.lastro.pipeline.filtros;

/** RN01: more entries than the configured limit. */
public class ExtratoGrandeDemaisException extends ExtratoRecusadoException {

    public ExtratoGrandeDemaisException(int quantidade, int limite) {
        super("O extrato tem %d lançamentos; o limite é %d.".formatted(quantidade, limite));
    }
}
