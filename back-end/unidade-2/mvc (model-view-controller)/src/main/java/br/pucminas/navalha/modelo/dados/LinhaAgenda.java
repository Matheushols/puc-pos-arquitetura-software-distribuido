package br.pucminas.navalha.modelo.dados;

import br.pucminas.navalha.modelo.entidades.StatusAgendamento;

import java.time.LocalTime;

/** One booking in the day's agenda. The flags are computed by the model, so the view has no rule (section 9.4). */
public record LinhaAgenda(long id, LocalTime inicio, LocalTime fim, String cliente, String servico,
                          StatusAgendamento status, boolean podeMarcarFalta, boolean podeConcluir) {
}
