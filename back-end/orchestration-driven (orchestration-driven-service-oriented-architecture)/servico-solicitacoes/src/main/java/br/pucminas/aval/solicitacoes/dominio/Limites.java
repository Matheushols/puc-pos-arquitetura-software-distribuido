package br.pucminas.aval.solicitacoes.dominio;

import java.time.LocalDate;
import java.time.Period;

/** RN01, the part the annotations of the request cannot express: the age on the day of the request. */
public final class Limites {

    static final int IDADE_MINIMA = 18;
    static final int IDADE_MAXIMA = 75;

    private Limites() {
    }

    public static boolean idadePermitida(LocalDate nascimento, LocalDate hoje) {
        int idade = Period.between(nascimento, hoje).getYears();
        return idade >= IDADE_MINIMA && idade <= IDADE_MAXIMA;
    }
}
