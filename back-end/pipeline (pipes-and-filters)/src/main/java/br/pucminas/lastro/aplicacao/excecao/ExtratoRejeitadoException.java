package br.pucminas.lastro.aplicacao.excecao;

/** The reader refused the file before the pipeline started (RN03, XXE, malformed content). */
public class ExtratoRejeitadoException extends RuntimeException {

    public enum Motivo {
        OUTRA_CONTA,
        CONTEUDO_INVALIDO
    }

    private final Motivo motivo;

    public ExtratoRejeitadoException(Motivo motivo, String mensagem, Throwable causa) {
        super(mensagem, causa);
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
