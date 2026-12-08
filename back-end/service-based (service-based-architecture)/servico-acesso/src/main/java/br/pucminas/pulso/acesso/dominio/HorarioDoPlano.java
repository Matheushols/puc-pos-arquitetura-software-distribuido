package br.pucminas.pulso.acesso.dominio;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZonedDateTime;

/** RN01: off-peak plans only enter from 6h to 17h, Monday to Friday, in the unit's local time. */
public final class HorarioDoPlano {

    private static final LocalTime ABRE = LocalTime.of(6, 0);
    private static final LocalTime FECHA = LocalTime.of(17, 0);

    private HorarioDoPlano() {
    }

    public static boolean permite(String faixaHorario, ZonedDateTime momentoNaUnidade) {
        if (!"FORA_DO_PICO".equals(faixaHorario)) {
            return true;
        }
        DayOfWeek dia = momentoNaUnidade.getDayOfWeek();
        LocalTime hora = momentoNaUnidade.toLocalTime();
        return dia != DayOfWeek.SATURDAY && dia != DayOfWeek.SUNDAY && !hora.isBefore(ABRE) && hora.isBefore(FECHA);
    }
}
