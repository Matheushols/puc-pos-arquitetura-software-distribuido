package br.pucminas.rotaviva.monitoramento.regras;

/**
 * RN05 and RN06: a position farther than half the corridor width from the planned route is outside;
 * the alert fires only at the third consecutive position outside, so a GPS error does not raise it.
 * Distances are compared in whole meters, the precision of a GPS fix: exactly 1,000 m is inside (T08).
 */
public final class AvaliadorDesvio {

    public enum Acao { NENHUMA, ALERTAR, RESOLVER }

    public record Avaliacao(EstadoDesvio estado, Acao acao) {
    }

    private final int confirmacoes;

    public AvaliadorDesvio(int confirmacoes) {
        this.confirmacoes = confirmacoes;
    }

    public Avaliacao avaliar(EstadoDesvio anterior, double distanciaM, int metadeLarguraM) {
        boolean fora = Math.round(distanciaM) > metadeLarguraM;
        if (!fora) {
            return new Avaliacao(EstadoDesvio.DENTRO, anterior.emDesvio() ? Acao.RESOLVER : Acao.NENHUMA);
        }
        int seguidas = anterior.foraSeguidas() + 1;
        boolean confirmaAgora = !anterior.emDesvio() && seguidas >= confirmacoes;
        return new Avaliacao(new EstadoDesvio(seguidas, anterior.emDesvio() || confirmaAgora),
                confirmaAgora ? Acao.ALERTAR : Acao.NENHUMA);
    }
}
