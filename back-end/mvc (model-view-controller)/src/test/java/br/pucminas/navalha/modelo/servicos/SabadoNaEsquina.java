package br.pucminas.navalha.modelo.servicos;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Section 16.1: the three barbers on Saturday 2026-12-19, with the agenda already booked at 08:00. */
final class SabadoNaEsquina {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    static final LocalDate SABADO = LocalDate.of(2026, 12, 19);

    private SabadoNaEsquina() {
    }

    static Instant as(String hora) {
        return SABADO.atTime(LocalTime.parse(hora)).atZone(FUSO).toInstant();
    }

    static DiaDeTrabalho rafael(Intervalo... extras) {
        return dia(new JornadaDoDia(t("09:00"), t("17:00"), t("12:00"), t("13:00")), extras,
                "09:00-09:50", "10:00-10:30", "10:30-11:00", "11:20-12:00",
                "13:00-13:50", "14:30-15:00", "15:00-15:20", "16:00-16:50");
    }

    static DiaDeTrabalho thiago(Intervalo... extras) {
        return dia(JornadaDoDia.semPausa(t("09:00"), t("14:00")), extras,
                "09:00-09:30", "09:30-10:20", "10:20-10:50", "11:00-11:50", "12:30-13:00");
    }

    static DiaDeTrabalho marcos(Intervalo... extras) {
        return dia(new JornadaDoDia(t("10:00"), t("18:00"), t("13:00"), t("14:00")), extras,
                "10:00-10:50", "11:00-11:30", "11:30-12:10", "14:00-14:30",
                "15:10-16:00", "16:00-16:30", "17:00-17:30");
    }

    static Intervalo intervalo(String de, String ate) {
        return new Intervalo(as(de), as(ate));
    }

    static LocalTime t(String hora) {
        return LocalTime.parse(hora);
    }

    private static DiaDeTrabalho dia(JornadaDoDia jornada, Intervalo[] extras, String... agendados) {
        List<Intervalo> ocupados = new ArrayList<>(List.of(extras));
        for (String agendado : agendados) {
            String[] partes = agendado.split("-");
            ocupados.add(intervalo(partes[0], partes[1]));
        }
        return new DiaDeTrabalho(SABADO, FUSO, Optional.of(jornada), ocupados);
    }
}
