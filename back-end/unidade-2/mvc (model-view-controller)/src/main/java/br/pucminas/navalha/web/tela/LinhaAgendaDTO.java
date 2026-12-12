package br.pucminas.navalha.web.tela;

import br.pucminas.navalha.modelo.dados.LinhaAgenda;
import br.pucminas.navalha.modelo.valores.StatusAgendamento;

/** Section 9.4: what the agenda shows of one booking, with the buttons already decided by the model. */
public record LinhaAgendaDTO(
        long id,
        String hora,              // "12:10"
        String fim,               // "13:00"
        String cliente,           // "Júnior"
        String servico,           // "Corte + barba"
        String status,            // "Confirmado"
        String classeCss,         // "status-confirmado"
        boolean podeMarcarFalta,  // computed by the model: now >= start + 15 min
        boolean podeConcluir,
        boolean mostrarAcoes      // only a confirmed booking can still be finished or missed
) {

    public static LinhaAgendaDTO de(LinhaAgenda l) {
        return new LinhaAgendaDTO(l.id(), Formatos.hora(l.inicio()), Formatos.hora(l.fim()), l.cliente(), l.servico(),
                Rotulos.status(l.status()), Rotulos.classe(l.status()), l.podeMarcarFalta(), l.podeConcluir(),
                l.status() == StatusAgendamento.CONFIRMADO);
    }
}
