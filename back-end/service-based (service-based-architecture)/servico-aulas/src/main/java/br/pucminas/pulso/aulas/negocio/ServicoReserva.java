package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Aula;
import br.pucminas.pulso.aulas.dominio.Reserva;
import br.pucminas.pulso.aulas.dominio.StatusReserva;
import br.pucminas.pulso.aulas.negocio.erros.OperacaoNaoPermitidaException;
import br.pucminas.pulso.aulas.negocio.erros.RecursoNaoEncontradoException;
import br.pucminas.pulso.aulas.negocio.erros.ReservaDuplicadaException;
import br.pucminas.pulso.aulas.persistencia.AulaRepository;
import br.pucminas.pulso.aulas.persistencia.ReservaRepository;
import br.pucminas.pulso.aulas.persistencia.SituacaoParaReservaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** RF07 to RF09: reserve, cancel and check in. */
@Service
public class ServicoReserva {

    private static final int TENTATIVAS = 5;
    private static final Duration CHECK_IN_ABRE_ANTES = Duration.ofMinutes(30);

    private final AulaRepository aulas;
    private final ReservaRepository reservas;
    private final SituacaoParaReservaRepository situacoes;
    private final ServicoGrade grade;
    private final ServicoFila fila;
    private final ServicoPenalidade penalidades;
    private final TransactionTemplate transacao;
    private final Relogio relogio;

    public ServicoReserva(AulaRepository aulas, ReservaRepository reservas, SituacaoParaReservaRepository situacoes,
                          ServicoGrade grade, ServicoFila fila, ServicoPenalidade penalidades,
                          TransactionTemplate transacao, Relogio relogio) {
        this.aulas = aulas;
        this.reservas = reservas;
        this.situacoes = situacoes;
        this.grade = grade;
        this.fila = fila;
        this.penalidades = penalidades;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /**
     * Two students racing for the last spot: the second commit fails the class version check,
     * is retried, sees the class full and goes to the waiting list, with no error (section 16).
     */
    public Reserva reservar(Long aulaId, Long alunoId) {
        try {
            return comNovasTentativas(() -> transacao.execute(status -> reservarNaTransacao(aulaId, alunoId)));
        } catch (DataIntegrityViolationException e) {
            // The same student reserving twice at the same time: UNIQUE (aula_id, aluno_id) decided (RN08).
            throw new ReservaDuplicadaException("O aluno já tem uma reserva nesta aula.");
        }
    }

    public ResultadoCancelamento cancelar(Long reservaId) {
        return comNovasTentativas(() -> transacao.execute(status -> cancelarNaTransacao(reservaId)));
    }

    /** RF09: check-in from 30 minutes before the start until the end of the class. */
    @Transactional
    public Reserva registrarPresenca(Long reservaId) {
        Reserva reserva = buscar(reservaId);
        Aula aula = aula(reserva.getAulaId());
        Instant agora = relogio.agora();
        if (!reserva.confirmada()) {
            throw new OperacaoNaoPermitidaException("Só uma reserva confirmada recebe presença.");
        }
        if (agora.isBefore(aula.getInicio().minus(CHECK_IN_ABRE_ANTES)) || aula.terminou(agora)) {
            throw new OperacaoNaoPermitidaException("O check-in abre 30 minutos antes do início e fecha no fim da aula.");
        }
        reserva.registrarPresenca();
        return reserva;
    }

    @Transactional(readOnly = true)
    public Reserva buscar(Long reservaId) {
        return reservas.findById(reservaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Reserva %d não encontrada.".formatted(reservaId)));
    }

    @Transactional(readOnly = true)
    public List<Reserva> doAluno(Long alunoId) {
        return reservas.findByAlunoIdOrderByCriadaEmDesc(alunoId);
    }

    private Reserva reservarNaTransacao(Long aulaId, Long alunoId) {
        Aula aula = aulas.buscarParaAlterarVagas(aulaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aula %d não encontrada.".formatted(aulaId)));
        Instant agora = relogio.agora();
        RegrasDeReserva.validar(situacoes.doAluno(alunoId), aula, agora, grade.fuso(aula.getUnidadeId()),
                penalidades.penalidadeAtivaAte(alunoId, agora));
        Optional<Reserva> anterior = reservas.findByAulaIdAndAlunoId(aulaId, alunoId);
        if (anterior.filter(reserva -> reserva.getStatus() != StatusReserva.CANCELADA).isPresent()) {
            throw new ReservaDuplicadaException("O aluno já tem uma reserva nesta aula.");
        }
        Lugar lugar = fila.lugarPara(aula, reservas.findByAulaId(aulaId));
        if (anterior.isPresent()) {
            anterior.get().reativar(lugar.status(), lugar.posicaoFila(), agora);
            return anterior.get();
        }
        return reservas.save(lugar.posicaoFila() == null
                ? Reserva.confirmada(aulaId, alunoId, agora)
                : Reserva.naFila(aulaId, alunoId, agora, lugar.posicaoFila()));
    }

    private ResultadoCancelamento cancelarNaTransacao(Long reservaId) {
        Reserva reserva = buscar(reservaId);
        if (!reserva.ativa()) {
            throw new OperacaoNaoPermitidaException("A reserva está %s.".formatted(reserva.getStatus()));
        }
        Aula aula = aulas.buscarParaAlterarVagas(reserva.getAulaId()).orElseThrow();
        Instant agora = relogio.agora();
        if (aula.comecou(agora)) {
            throw new OperacaoNaoPermitidaException("A aula já começou.");
        }
        List<Reserva> daAula = reservas.findByAulaId(aula.getId());
        Reserva gerenciada = daAula.stream().filter(r -> r.getId().equals(reservaId)).findFirst().orElseThrow();
        ResultadoCancelamento resultado = fila.cancelar(gerenciada, aula, daAula, agora);
        if (resultado.contouFalta()) {
            penalidades.avaliar(reserva.getAlunoId(), agora);
        }
        return resultado;
    }

    private Aula aula(Long aulaId) {
        return aulas.findById(aulaId).orElseThrow();
    }

    private static <T> T comNovasTentativas(Supplier<T> operacao) {
        for (int tentativa = 1; ; tentativa++) {
            try {
                return operacao.get();
            } catch (ObjectOptimisticLockingFailureException e) {
                if (tentativa == TENTATIVAS) {
                    throw e;
                }
            }
        }
    }
}
