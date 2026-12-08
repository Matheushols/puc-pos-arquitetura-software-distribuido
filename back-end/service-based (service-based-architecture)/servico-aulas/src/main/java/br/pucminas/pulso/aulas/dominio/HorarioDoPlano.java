package br.pucminas.pulso.aulas.dominio;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZonedDateTime;

/**
 * RN01 and RN07: off-peak plans only book classes that start from 6h to 17h, Monday to Friday.
 * Acesso has its own copy of this rule on purpose: there is no shared module between services (section 12).
 */
public final class HorarioDoPlano {

    private static final LocalTime ABRE = LocalTime.of(6, 0);
    private static final LocalTime FECHA = LocalTime.of(17, 0);

    private HorarioDoPlano() {
    }

    public static boolean permite(String faixaHorario, ZonedDateTime inicioNaUnidade) {
        if (!"FORA_DO_PICO".equals(faixaHorario)) {
            return true;
        }
        DayOfWeek dia = inicioNaUnidade.getDayOfWeek();
        LocalTime hora = inicioNaUnidade.toLocalTime();
        return dia != DayOfWeek.SATURDAY && dia != DayOfWeek.SUNDAY && !hora.isBefore(ABRE) && hora.isBefore(FECHA);
    }
}
