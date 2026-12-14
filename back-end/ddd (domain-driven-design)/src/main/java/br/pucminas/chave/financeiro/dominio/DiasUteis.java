package br.pucminas.chave.financeiro.dominio;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** Business days: Monday to Friday. National holidays are not in the MVP. */
public final class DiasUteis {

    private DiasUteis() {
    }

    public static LocalDate somar(LocalDate data, int dias) {
        LocalDate resultado = data;
        int restantes = dias;
        while (restantes > 0) {
            resultado = resultado.plusDays(1);
            if (resultado.getDayOfWeek() != DayOfWeek.SATURDAY && resultado.getDayOfWeek() != DayOfWeek.SUNDAY) {
                restantes--;
            }
        }
        return resultado;
    }
}
