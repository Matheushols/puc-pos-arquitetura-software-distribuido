package br.pucminas.volta.antifraude.dominio;

import java.math.BigDecimal;

/**
 * What the rules know about the user when a purchase arrives.
 *
 * @param comprasNaJanela   purchases in the last 60 minutes, this one included
 * @param comprasAnteriores purchases evaluated before this one
 * @param mediaAnteriores   their average amount (zero when there are none)
 */
public record Historico(long comprasNaJanela, long comprasAnteriores, BigDecimal mediaAnteriores) {
}
