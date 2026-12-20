package br.pucminas.balcao.pedidos.dominio;

/**
 * Section 17.1. The events come from four topics, so one may overtake another. The stage makes the order move only
 * forward: what arrives late describes something the order has already passed.
 */
public enum StatusPedido {
    CRIADO(0), RESERVADO(1), CONFIRMADO(2), AGUARDANDO_RECEITA(2), PRONTO(3), RETIRADO(4),
    CONCLUIDO(5), CANCELADO(5), EXPIRADO(5);

    private final int etapa;

    StatusPedido(int etapa) {
        this.etapa = etapa;
    }

    public boolean podeIrPara(StatusPedido destino) {
        return destino.etapa > etapa;
    }

    /** The store already has the order, so only the store can say whether it can still be cancelled. */
    public boolean naLoja() {
        return this == CONFIRMADO || this == AGUARDANDO_RECEITA || this == PRONTO;
    }
}
