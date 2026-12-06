package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.aplicacao.excecao.RecursoNaoEncontradoException;
import br.pucminas.lastro.aplicacao.excecao.TituloIncompativelException;
import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.dominio.OrigemConciliacao;
import br.pucminas.lastro.dominio.StatusLancamento;
import br.pucminas.lastro.dominio.Titulo;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.LancamentoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** RF09 to RF14: what a person does with the entries the pipeline could not decide alone. */
@Service
public class ConciliacaoManualService {

    private static final Set<StatusLancamento> RESOLVIDOS =
            EnumSet.of(StatusLancamento.CONCILIADO, StatusLancamento.REGISTRADO_SEM_TITULO);

    private final ContaBancariaRepository contas;
    private final LancamentoRepository lancamentos;
    private final TituloRepository titulos;

    public ConciliacaoManualService(ContaBancariaRepository contas, LancamentoRepository lancamentos,
                                    TituloRepository titulos) {
        this.contas = contas;
        this.lancamentos = lancamentos;
        this.titulos = titulos;
    }

    @Transactional(readOnly = true)
    public List<Lancamento> listar(long contaId, StatusLancamento status, LocalDate de, LocalDate ate) {
        exigirConta(contaId);
        return lancamentos.buscar(contaId, status, de, ate);
    }

    @Transactional(readOnly = true)
    public LancamentoDetalhado detalhar(long lancamentoId) {
        return LancamentoDetalhado.de(lancamento(lancamentoId));
    }

    /** RF10 and RF11: confirms a suggestion or links a pending entry. */
    @Transactional
    public LancamentoDetalhado conciliar(long lancamentoId, long tituloId) {
        Lancamento lancamento = lancamento(lancamentoId);
        Titulo titulo = titulos.findById(tituloId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Título", tituloId));
        exigirCompatibilidade(lancamento, titulo);
        lancamento.conciliarManualmente(titulo);
        return LancamentoDetalhado.de(lancamento);
    }

    /** RF12 */
    @Transactional
    public LancamentoDetalhado registrarSemTitulo(long lancamentoId, String categoria) {
        Lancamento lancamento = lancamento(lancamentoId);
        lancamento.registrarSemTitulo(categoria, OrigemConciliacao.MANUAL);
        return LancamentoDetalhado.de(lancamento);
    }

    @Transactional
    public LancamentoDetalhado rejeitarSugestoes(long lancamentoId) {
        Lancamento lancamento = lancamento(lancamentoId);
        lancamento.rejeitarSugestoes();
        return LancamentoDetalhado.de(lancamento);
    }

    /** RF13 */
    @Transactional
    public LancamentoDetalhado desfazer(long lancamentoId) {
        Lancamento lancamento = lancamento(lancamentoId);
        lancamento.desfazer();
        return LancamentoDetalhado.de(lancamento);
    }

    /** RF14 */
    @Transactional(readOnly = true)
    public ResumoMes resumir(long contaId, YearMonth mes) {
        exigirConta(contaId);
        List<Lancamento> doMes = lancamentos.buscar(contaId, null, mes.atDay(1), mes.atEndOfMonth());
        List<Lancamento> resolvidos = doMes.stream().filter(lancamento -> RESOLVIDOS.contains(lancamento.getStatus()))
                .toList();
        return new ResumoMes(mes,
                soma(resolvidos.stream().map(Lancamento::getValor).filter(valor -> valor.signum() > 0).toList()),
                soma(resolvidos.stream().map(Lancamento::getValor).filter(valor -> valor.signum() < 0).toList()),
                contar(doMes, StatusLancamento.CONCILIADO), contar(doMes, StatusLancamento.REGISTRADO_SEM_TITULO),
                contar(doMes, StatusLancamento.SUGESTAO), contar(doMes, StatusLancamento.PENDENTE));
    }

    /** Partial payments and interest are out of the MVP, so even a manual link needs the exact amount. */
    private static void exigirCompatibilidade(Lancamento lancamento, Titulo titulo) {
        if (!lancamento.getSentido().combinaCom(titulo.getTipo())) {
            throw new TituloIncompativelException("Crédito só concilia com título a receber e débito com título a pagar.");
        }
        if (lancamento.getValor().abs().compareTo(titulo.getValor()) != 0) {
            throw new TituloIncompativelException("O valor do título é diferente do valor do lançamento.");
        }
    }

    private Lancamento lancamento(long id) {
        return lancamentos.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Lançamento", id));
    }

    private void exigirConta(long contaId) {
        if (!contas.existsById(contaId)) {
            throw new RecursoNaoEncontradoException("Conta", contaId);
        }
    }

    private static BigDecimal soma(List<BigDecimal> valores) {
        return valores.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static int contar(List<Lancamento> doMes, StatusLancamento status) {
        return (int) doMes.stream().filter(lancamento -> lancamento.getStatus() == status).count();
    }
}
