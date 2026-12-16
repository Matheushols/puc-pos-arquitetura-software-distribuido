package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.entidades.Reserva;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The free days to suggest when an area is taken: the next ones of the same kind as the day asked for (a weekend
 * day for a Saturday, a weekday for a Wednesday), still inside the booking window (RN10).
 */
final class SugestaoDeDatas {

    static final int QUANTIDADE = 2;

    private SugestaoDeDatas() {
    }

    static List<LocalDate> proximasLivres(LocalDate pedido, LocalDate hoje, Set<LocalDate> ocupados) {
        LocalDate ultimo = ultimoDiaPermitido(hoje);
        return Stream.iterate(pedido.plusDays(1), dia -> !dia.isAfter(ultimo), dia -> dia.plusDays(1))
                .filter(dia -> fimDeSemana(dia) == fimDeSemana(pedido))
                .filter(dia -> !ocupados.contains(dia))
                .limit(QUANTIDADE)
                .toList();
    }

    static LocalDate ultimoDiaPermitido(LocalDate hoje) {
        return hoje.plusDays(Reserva.ANTECEDENCIA_MAXIMA_DIAS);
    }

    private static boolean fimDeSemana(LocalDate dia) {
        return dia.getDayOfWeek() == DayOfWeek.SATURDAY || dia.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}
