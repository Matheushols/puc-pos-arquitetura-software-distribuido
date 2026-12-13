package br.pucminas.navalha.modelo.dados;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** RF10: one column per professional and one row per 10 minutes, plus the options of the fit-in form (RF12). */
public record AgendaDoDia(LocalDate dia, List<LocalTime> horas, List<ColunaAgenda> colunas, boolean gerente,
                          List<OpcaoServico> servicos, List<OpcaoProfissional> profissionais) {
}
