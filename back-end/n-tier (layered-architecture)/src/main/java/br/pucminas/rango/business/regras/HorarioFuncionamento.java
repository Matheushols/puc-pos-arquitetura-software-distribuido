package br.pucminas.rango.business.regras;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

/** RN01: a restaurant is open within [opening, closing) in its time zone, unless paused. */
public final class HorarioFuncionamento {

    private final ZoneId fuso;

    public HorarioFuncionamento(ZoneId fuso) {
        this.fuso = fuso;
    }

    public boolean estaAberto(LocalTime abertura, LocalTime fechamento, boolean pausado, Instant agora) {
        return estaAberto(abertura, fechamento, pausado, LocalTime.ofInstant(agora, fuso));
    }

    public boolean estaAberto(LocalTime abertura, LocalTime fechamento, boolean pausado, LocalTime hora) {
        return !pausado && dentroDoIntervalo(abertura, fechamento, hora);
    }

    private static boolean dentroDoIntervalo(LocalTime abertura, LocalTime fechamento, LocalTime hora) {
        if (abertura.equals(fechamento)) {
            return true; // same opening and closing time means open all day
        }
        boolean depoisDaAbertura = !hora.isBefore(abertura);
        boolean antesDoFechamento = hora.isBefore(fechamento);
        if (cruzaMeiaNoite(abertura, fechamento)) {
            return depoisDaAbertura || antesDoFechamento;
        }
        return depoisDaAbertura && antesDoFechamento;
    }

    private static boolean cruzaMeiaNoite(LocalTime abertura, LocalTime fechamento) {
        return fechamento.isBefore(abertura);
    }
}
