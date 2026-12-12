package br.pucminas.trilha.avaliacoes.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** RN14: the average of the grades with one decimal place; under 5 reviews the course shows "novo". */
public record NotaDoCurso(String cursoId, BigDecimal nota, int totalAvaliacoes) {

    public static final int MINIMO_DE_AVALIACOES = 5;

    public static NotaDoCurso de(String cursoId, long somaDasNotas, int totalAvaliacoes) {
        if (totalAvaliacoes < MINIMO_DE_AVALIACOES) {
            return new NotaDoCurso(cursoId, null, totalAvaliacoes);
        }
        BigDecimal media = BigDecimal.valueOf(somaDasNotas)
                .divide(BigDecimal.valueOf(totalAvaliacoes), 1, RoundingMode.HALF_UP);
        return new NotaDoCurso(cursoId, media, totalAvaliacoes);
    }

    public boolean novo() {
        return nota == null;
    }
}
