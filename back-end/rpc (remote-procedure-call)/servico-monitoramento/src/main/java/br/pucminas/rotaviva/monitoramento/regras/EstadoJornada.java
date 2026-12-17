package br.pucminas.rotaviva.monitoramento.regras;

import java.time.Duration;
import java.time.Instant;

/**
 * Running state of one driver's continuous driving.
 *
 * @param direcaoContinua  driving time since the last pause of 30 minutes or more
 * @param ultimaPosicao    instant of the last position counted
 * @param ultimaVelocidade speed at that position: it says whether the next interval was spent driving
 * @param paradoDesde      first stopped position of the current stop, null while moving
 * @param avisoEmitido     the 15-minute warning was raised in this driving period
 * @param limiteEmitido    the limit alert was raised in this driving period
 */
public record EstadoJornada(
        Duration direcaoContinua,
        Instant ultimaPosicao,
        int ultimaVelocidade,
        Instant paradoDesde,
        boolean avisoEmitido,
        boolean limiteEmitido) {

    public static EstadoJornada inicial() {
        return new EstadoJornada(Duration.ZERO, null, 0, null, false, false);
    }
}
