package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Aula;
import br.pucminas.pulso.aulas.dominio.Reserva;
import br.pucminas.pulso.aulas.persistencia.AulaRepository;
import br.pucminas.pulso.aulas.persistencia.ReservaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Scheduler work (section 2): when a class starts, whoever is still in line expires; when it ends,
 * confirmed reservations without check-in become absences (RN11).
 */
@Service
public class ServicoFechamento {

    private final AulaRepository aulas;
    private final ReservaRepository reservas;
    private final ServicoPenalidade penalidades;

    public ServicoFechamento(AulaRepository aulas, ReservaRepository reservas, ServicoPenalidade penalidades) {
        this.aulas = aulas;
        this.reservas = reservas;
        this.penalidades = penalidades;
    }

    @Transactional
    public void fechar(Instant agora) {
        for (Aula aula : aulas.agendadasQueJaComecaram(agora)) {
            for (Reserva reserva : reservas.findByAulaId(aula.getId())) {
                if (reserva.naFila()) {
                    reserva.expirar();
                } else if (reserva.confirmada() && aula.terminou(agora)) {
                    reserva.registrarFalta(aula.fim());
                    penalidades.avaliar(reserva.getAlunoId(), aula.fim());
                }
            }
            if (aula.terminou(agora)) {
                aula.encerrar();
            }
        }
    }
}
