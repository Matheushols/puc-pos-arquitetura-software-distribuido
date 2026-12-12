package br.pucminas.navalha.modelo.servicos;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Section 11.1: the free starts of one professional on one day. Plain Java, with no database or HTTP, so it is
 * tested without starting anything.
 */
public final class CalculadoraHorarios {

    /** RN01: bookings start on multiples of 10 minutes. */
    public static final int GRADE_MINUTOS = 10;

    /**
     * RN02: a start {@code t} is free when [t, t + duracao) fits in the journey and crosses neither the pause, nor a
     * block, nor another active booking. Starts before {@code inicioMinimo} are skipped (RN03).
     */
    public List<LocalTime> livres(DiaDeTrabalho dia, Duration duracao, Instant inicioMinimo) {
        if (dia.jornada().isEmpty()) {
            return List.of();
        }
        JornadaDoDia jornada = dia.jornada().get();
        List<Intervalo> ocupados = ocupadosComPausa(dia, jornada);
        int duracaoMin = (int) duracao.toMinutes();
        List<LocalTime> livres = new ArrayList<>();
        for (int m = primeiroMinutoDaGrade(jornada.inicio()); m + duracaoMin <= minutoFinal(jornada.fim()); m += GRADE_MINUTOS) {
            LocalTime t = LocalTime.ofSecondOfDay(m * 60L);
            Intervalo candidato = new Intervalo(dia.instante(t), dia.instante(t).plus(duracao));
            if (!candidato.inicio().isBefore(inicioMinimo) && ocupados.stream().noneMatch(candidato::cruza)) {
                livres.add(t);
            }
        }
        return livres;
    }

    public boolean estaLivre(DiaDeTrabalho dia, Duration duracao, LocalTime inicio, Instant inicioMinimo) {
        return livres(dia, duracao, inicioMinimo).contains(inicio);
    }

    public static boolean estaNaGrade(LocalTime hora) {
        return hora.getSecond() == 0 && hora.getNano() == 0 && hora.getMinute() % GRADE_MINUTOS == 0;
    }

    private static List<Intervalo> ocupadosComPausa(DiaDeTrabalho dia, JornadaDoDia jornada) {
        if (!jornada.temPausa()) {
            return dia.ocupados();
        }
        Intervalo pausa = new Intervalo(dia.instante(jornada.pausaInicio()), dia.instante(jornada.pausaFim()));
        return Stream.concat(dia.ocupados().stream(), Stream.of(pausa)).toList();
    }

    private static int primeiroMinutoDaGrade(LocalTime inicio) {
        int minuto = (int) Math.ceil(inicio.toSecondOfDay() / 60.0);
        return (minuto + GRADE_MINUTOS - 1) / GRADE_MINUTOS * GRADE_MINUTOS;
    }

    /** A journey that ends at midnight ends at minute 1440, not at minute 0. */
    private static int minutoFinal(LocalTime fim) {
        return fim.equals(LocalTime.MIDNIGHT) ? 24 * 60 : fim.toSecondOfDay() / 60;
    }
}
