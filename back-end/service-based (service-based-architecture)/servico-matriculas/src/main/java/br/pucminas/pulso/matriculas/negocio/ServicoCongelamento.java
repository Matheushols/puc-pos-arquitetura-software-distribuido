package br.pucminas.pulso.matriculas.negocio;

import br.pucminas.pulso.matriculas.dominio.AlunoEmDia;
import br.pucminas.pulso.matriculas.dominio.Congelamento;
import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.Periodo;
import br.pucminas.pulso.matriculas.dominio.StatusMatricula;
import br.pucminas.pulso.matriculas.negocio.erros.OperacaoNaoPermitidaException;
import br.pucminas.pulso.matriculas.persistencia.AlunoEmDiaRepository;
import br.pucminas.pulso.matriculas.persistencia.CongelamentoRepository;
import br.pucminas.pulso.matriculas.persistencia.MatriculaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** RF03: freezes and unfreezes enrollments (RN04). */
@Service
public class ServicoCongelamento {

    private final MatriculaRepository matriculas;
    private final CongelamentoRepository congelamentos;
    private final AlunoEmDiaRepository alunosEmDia;
    private final ServicoMatricula servicoMatricula;
    private final Hoje hoje;

    public ServicoCongelamento(MatriculaRepository matriculas, CongelamentoRepository congelamentos,
                               AlunoEmDiaRepository alunosEmDia, ServicoMatricula servicoMatricula, Hoje hoje) {
        this.matriculas = matriculas;
        this.congelamentos = congelamentos;
        this.alunosEmDia = alunosEmDia;
        this.servicoMatricula = servicoMatricula;
        this.hoje = hoje;
    }

    /** A freeze that starts today takes effect now; a later one is started by the daily job. */
    @Transactional
    public Congelamento congelar(Long matriculaId, Periodo periodo, String motivo) {
        Matricula matricula = servicoMatricula.buscar(matriculaId);
        List<Periodo> anteriores = congelamentos.findByMatriculaIdOrderByInicio(matriculaId).stream()
                .map(Congelamento::periodo)
                .toList();
        RegrasDeCongelamento.validar(matricula, anteriores, periodo, hoje.data(), alunoEmDia(matricula.getAlunoId()));
        Congelamento congelamento = congelamentos.save(new Congelamento(matriculaId, periodo, motivo));
        if (periodo.contem(hoje.data())) {
            matricula.iniciarCongelamento(periodo.dias());
        }
        return congelamento;
    }

    /** Early unfreeze: the days not used go back to the student's yearly balance and stop pushing the dates. */
    @Transactional
    public Matricula descongelar(Long matriculaId) {
        Matricula matricula = servicoMatricula.buscar(matriculaId);
        if (matricula.getStatus() != StatusMatricula.CONGELADA) {
            throw new OperacaoNaoPermitidaException("A matrícula não está congelada.");
        }
        Congelamento atual = congelamentos.emVigor(matriculaId, hoje.data())
                .orElseThrow(() -> new IllegalStateException("Matrícula congelada sem congelamento em vigor: " + matriculaId));
        matricula.descongelarAntes(diasNaoUsados(atual));
        return matricula;
    }

    /** Daily job: ends the freezes that are over and starts the ones that begin today. */
    @Transactional
    public void atualizarSituacoes(LocalDate dia) {
        for (Matricula congelada : matriculas.findByStatus(StatusMatricula.CONGELADA)) {
            if (congelamentos.emVigor(congelada.getId(), dia).isEmpty()) {
                congelada.terminarCongelamento();
            }
        }
        for (Congelamento congelamento : congelamentos.emVigorNoDia(dia)) {
            Matricula matricula = servicoMatricula.buscar(congelamento.getMatriculaId());
            if (matricula.getStatus() == StatusMatricula.ATIVA) {
                matricula.iniciarCongelamento(congelamento.periodo().dias());
            }
        }
    }

    private int diasNaoUsados(Congelamento atual) {
        if (atual.usouDiasAntesDe(hoje.data())) {
            return atual.encerrarAntes(hoje.data());
        }
        congelamentos.delete(atual);
        return atual.periodo().dias();
    }

    /** A student without monthly fees yet has nothing overdue. */
    private boolean alunoEmDia(Long alunoId) {
        return alunosEmDia.findById(alunoId).map(AlunoEmDia::isEmDia).orElse(true);
    }
}
