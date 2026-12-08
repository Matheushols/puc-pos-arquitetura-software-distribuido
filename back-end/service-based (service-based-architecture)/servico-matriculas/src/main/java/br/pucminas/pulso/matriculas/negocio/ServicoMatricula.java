package br.pucminas.pulso.matriculas.negocio;

import br.pucminas.pulso.matriculas.dominio.Matricula;
import br.pucminas.pulso.matriculas.dominio.Periodo;
import br.pucminas.pulso.matriculas.dominio.Plano;
import br.pucminas.pulso.matriculas.dominio.StatusMatricula;
import br.pucminas.pulso.matriculas.negocio.erros.AlunoComMatriculaAtivaException;
import br.pucminas.pulso.matriculas.negocio.erros.OperacaoNaoPermitidaException;
import br.pucminas.pulso.matriculas.persistencia.CongelamentoRepository;
import br.pucminas.pulso.matriculas.persistencia.FinanceiroClient;
import br.pucminas.pulso.matriculas.persistencia.MatriculaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/** RF02 and RF04: enrolls, cancels and ends enrollments. */
@Service
public class ServicoMatricula {

    private final MatriculaRepository matriculas;
    private final CongelamentoRepository congelamentos;
    private final ServicoCadastro cadastro;
    private final FinanceiroClient financeiro;
    private final TransactionTemplate transacao;
    private final Hoje hoje;

    public ServicoMatricula(MatriculaRepository matriculas, CongelamentoRepository congelamentos,
                            ServicoCadastro cadastro, FinanceiroClient financeiro, TransactionTemplate transacao,
                            Hoje hoje) {
        this.matriculas = matriculas;
        this.congelamentos = congelamentos;
        this.cadastro = cadastro;
        this.financeiro = financeiro;
        this.transacao = transacao;
        this.hoje = hoje;
    }

    /**
     * The enrollment is saved first, then Financeiro is asked for the first charge, outside the transaction.
     * If Financeiro is down, the enrollment stays AGUARDANDO_COBRANCA and the retry job finishes it (section 10).
     */
    public Matricula matricular(Long alunoId, Long planoId, Long unidadeBaseId) {
        Matricula matricula = transacao.execute(status -> gravarNova(alunoId, planoId, unidadeBaseId));
        return ativarSeCobrada(matricula);
    }

    /** Asks Financeiro again for the first charge. Used by the retry job. */
    public Matricula ativarSeCobrada(Matricula matricula) {
        if (!financeiro.gerarPrimeiraCobranca(matricula)) {
            return matricula;
        }
        return transacao.execute(status -> {
            Matricula atual = buscar(matricula.getId());
            atual.ativar();
            return atual;
        });
    }

    @Transactional(readOnly = true)
    public List<Matricula> aguardandoCobranca() {
        return matriculas.findByStatus(StatusMatricula.AGUARDANDO_COBRANCA);
    }

    @Transactional(readOnly = true)
    public Matricula buscar(Long id) {
        return matriculas.findById(id).orElseThrow(() -> ServicoCadastro.naoEncontrado("Matrícula", id));
    }

    @Transactional(readOnly = true)
    public SimulacaoCancelamento simularCancelamento(Long id) {
        Matricula matricula = buscar(id);
        return CalculadoraMultaCancelamento.simular(matricula, periodosCongelados(id), hoje.data());
    }

    /** RN05: the fine is frozen in the enrollment. Overdue fees stay with Financeiro. */
    @Transactional
    public Matricula cancelar(Long id) {
        Matricula matricula = buscar(id);
        SimulacaoCancelamento simulacao = CalculadoraMultaCancelamento.simular(matricula, periodosCongelados(id),
                hoje.data());
        matricula.cancelar(hoje.data(), simulacao.multa());
        return matricula;
    }

    @Transactional
    public Matricula encerrar(Long id) {
        Matricula matricula = buscar(id);
        matricula.encerrar(hoje.data());
        return matricula;
    }

    private Matricula gravarNova(Long alunoId, Long planoId, Long unidadeBaseId) {
        cadastro.buscarAluno(alunoId);
        cadastro.buscarUnidade(unidadeBaseId);
        Plano plano = cadastro.buscarPlano(planoId);
        if (!plano.isAtivo() || !plano.ofereceNaUnidade(unidadeBaseId)) {
            throw new OperacaoNaoPermitidaException("O plano %s não é oferecido nesta unidade.".formatted(plano.getNome()));
        }
        if (matriculas.existsByAlunoIdAndStatusIn(alunoId, StatusMatricula.VIGENTES)) {
            throw alunoJaMatriculado();
        }
        try {
            return matriculas.saveAndFlush(Matricula.nova(alunoId, plano, unidadeBaseId, hoje.data()));
        } catch (DataIntegrityViolationException e) {
            // Two simultaneous enrollments: the partial unique index decides (RN02).
            throw alunoJaMatriculado();
        }
    }

    private List<Periodo> periodosCongelados(Long matriculaId) {
        return congelamentos.findByMatriculaIdOrderByInicio(matriculaId).stream()
                .map(c -> c.periodo())
                .toList();
    }

    private static AlunoComMatriculaAtivaException alunoJaMatriculado() {
        return new AlunoComMatriculaAtivaException("O aluno já tem uma matrícula ativa.");
    }
}
