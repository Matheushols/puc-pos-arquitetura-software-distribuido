package br.pucminas.volta.carteira.dominio;

/**
 * RN10, RN12: every entry moves money between "pending", "available" and the outside world. The amount of an entry is
 * always positive; its type says what it does to each balance.
 */
public enum TipoLancamento {
    CASHBACK_PENDENTE(0, 1),
    CASHBACK_LIBERADO(1, -1),
    CASHBACK_ESTORNADO(0, -1),
    BONUS_INDICACAO(1, 0),
    SAQUE(-1, 0),
    SAQUE_ESTORNO(1, 0);

    private final int sinalDisponivel;
    private final int sinalPendente;

    TipoLancamento(int sinalDisponivel, int sinalPendente) {
        this.sinalDisponivel = sinalDisponivel;
        this.sinalPendente = sinalPendente;
    }

    public int sinalDisponivel() {
        return sinalDisponivel;
    }

    public int sinalPendente() {
        return sinalPendente;
    }
}
