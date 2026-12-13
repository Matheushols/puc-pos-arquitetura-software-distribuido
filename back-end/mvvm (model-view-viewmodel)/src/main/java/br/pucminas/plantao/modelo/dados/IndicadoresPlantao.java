package br.pucminas.plantao.modelo.dados;

import java.time.LocalDate;
import java.util.List;

/** RN12: the indicators of one shift day, by colour and in total. */
public record IndicadoresPlantao(LocalDate dia, List<IndicadorCor> porCor, int atendidos, int noPrazo,
                                 long maiorEsperaMin, String senhaDaMaiorEspera) {

    public double percentualNoPrazo() {
        return atendidos == 0 ? 0 : noPrazo * 100.0 / atendidos;
    }
}
