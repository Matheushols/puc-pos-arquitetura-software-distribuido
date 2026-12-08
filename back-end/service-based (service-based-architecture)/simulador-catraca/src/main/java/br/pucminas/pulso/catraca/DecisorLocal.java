package br.pucminas.pulso.catraca;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * RN14: the offline decision. The list already holds only students in force, not blocked and allowed in this unit,
 * so the turnstile only checks the off-peak time range and the double pass (RN12, items 3 and 5).
 */
class DecisorLocal {

    private static final Duration ANTIPASSAGEM_DUPLA = Duration.ofMinutes(2);
    private static final LocalTime ABRE = LocalTime.of(6, 0);
    private static final LocalTime FECHA = LocalTime.of(17, 0);

    private final ZoneId fuso;
    private final Map<String, Instant> ultimaEntrada = new HashMap<>();

    DecisorLocal(ZoneId fuso) {
        this.fuso = fuso;
    }

    Decisao decidir(ListaLocal lista, String carteirinha, Instant agora) {
        Optional<ListaLocal.Liberado> aluno = lista.alunos().stream()
                .filter(liberado -> liberado.carteirinha().equals(carteirinha))
                .findFirst();
        if (aluno.isEmpty()) {
            return negar("CARTEIRINHA_DESCONHECIDA", "Procure a recepção");
        }
        if (!dentroDoHorario(aluno.get().faixaHorario(), agora.atZone(fuso))) {
            return negar("FORA_DO_HORARIO", "Fora do horário do plano");
        }
        Instant anterior = ultimaEntrada.get(carteirinha);
        if (anterior != null && agora.isBefore(anterior.plus(ANTIPASSAGEM_DUPLA))) {
            return negar("PASSAGEM_DUPLA", "Entrada já registrada");
        }
        ultimaEntrada.put(carteirinha, agora);
        return new Decisao(true, null, "Bom treino, " + aluno.get().primeiroNome() + "!", Modo.LISTA_LOCAL);
    }

    /** Online entries also count for the double pass check when the connection drops right after. */
    void registrarEntradaOnline(String carteirinha, Instant agora) {
        ultimaEntrada.put(carteirinha, agora);
    }

    private static boolean dentroDoHorario(String faixaHorario, ZonedDateTime momento) {
        if (!"FORA_DO_PICO".equals(faixaHorario)) {
            return true;
        }
        DayOfWeek dia = momento.getDayOfWeek();
        LocalTime hora = momento.toLocalTime();
        return dia != DayOfWeek.SATURDAY && dia != DayOfWeek.SUNDAY && !hora.isBefore(ABRE) && hora.isBefore(FECHA);
    }

    private static Decisao negar(String motivo, String mensagem) {
        return new Decisao(false, motivo, mensagem, Modo.LISTA_LOCAL);
    }
}
