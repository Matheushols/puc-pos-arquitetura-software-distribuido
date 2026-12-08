package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.PenalidadeReserva;
import br.pucminas.pulso.aulas.persistencia.PenalidadeRepository;
import br.pucminas.pulso.aulas.persistencia.ReservaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** RN11: three absences in 30 days suspend new reservations for 7 days. Gym access is not affected. */
@Service
public class ServicoPenalidade {

    static final int FALTAS_PARA_PENALIDADE = 3;
    static final Duration JANELA_DAS_FALTAS = Duration.ofDays(30);
    static final Duration DURACAO_DA_PENALIDADE = Duration.ofDays(7);

    private final ReservaRepository reservas;
    private final PenalidadeRepository penalidades;

    public ServicoPenalidade(ReservaRepository reservas, PenalidadeRepository penalidades) {
        this.reservas = reservas;
        this.penalidades = penalidades;
    }

    /** Called right after an absence is recorded, in the same transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void avaliar(Long alunoId, Instant faltaEm) {
        reservas.flush();
        boolean jaPenalizado = penalidades.ativaAte(alunoId, faltaEm).isPresent();
        long faltas = reservas.faltasEntre(alunoId, faltaEm.minus(JANELA_DAS_FALTAS), faltaEm);
        if (!jaPenalizado && faltas >= FALTAS_PARA_PENALIDADE) {
            penalidades.save(new PenalidadeReserva(alunoId, faltaEm, faltaEm.plus(DURACAO_DA_PENALIDADE)));
        }
    }

    @Transactional(readOnly = true)
    public Optional<Instant> penalidadeAtivaAte(Long alunoId, Instant agora) {
        return penalidades.ativaAte(alunoId, agora);
    }
}
