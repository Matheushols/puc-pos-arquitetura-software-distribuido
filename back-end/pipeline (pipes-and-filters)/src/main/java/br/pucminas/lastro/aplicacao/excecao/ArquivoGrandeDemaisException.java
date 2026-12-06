package br.pucminas.lastro.aplicacao.excecao;

/** RN01: the file is larger than the configured limit. */
public class ArquivoGrandeDemaisException extends RuntimeException {

    public ArquivoGrandeDemaisException(long limiteEmBytes) {
        super("O arquivo passa do limite de %d MB.".formatted(limiteEmBytes / (1024 * 1024)));
    }

    /** RN01 also limits the number of entries, which only the reader can count. */
    public ArquivoGrandeDemaisException(String mensagem) {
        super(mensagem);
    }
}
