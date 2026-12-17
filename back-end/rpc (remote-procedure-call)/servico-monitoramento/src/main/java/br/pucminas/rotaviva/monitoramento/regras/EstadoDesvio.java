package br.pucminas.rotaviva.monitoramento.regras;

/**
 * @param foraSeguidas consecutive positions outside the corridor
 * @param emDesvio     a route deviation alert is open for this excursion
 */
public record EstadoDesvio(int foraSeguidas, boolean emDesvio) {

    public static final EstadoDesvio DENTRO = new EstadoDesvio(0, false);
}
