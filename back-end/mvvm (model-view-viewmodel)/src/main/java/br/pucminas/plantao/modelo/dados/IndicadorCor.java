package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.Cor;

/** RN12, one colour: how many were called, the mean wait, and how many were called within the target. */
public record IndicadorCor(Cor cor, int atendidos, double esperaMediaMin, int noPrazo) {

    public double percentualNoPrazo() {
        return atendidos == 0 ? 0 : noPrazo * 100.0 / atendidos;
    }
}
