package br.pucminas.volta.compras.aplicacao;

/** The store sent more webhooks this minute than its limit (429). */
public class LimiteExcedidoException extends RuntimeException {

    private final long segundosParaTentarDeNovo;

    public LimiteExcedidoException(long segundosParaTentarDeNovo) {
        super("Limite de webhooks por minuto da loja excedido.");
        this.segundosParaTentarDeNovo = segundosParaTentarDeNovo;
    }

    public long segundosParaTentarDeNovo() {
        return segundosParaTentarDeNovo;
    }
}
