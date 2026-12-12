package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.modelo.dados.ComissaoProfissional;
import br.pucminas.navalha.modelo.dados.Operador;
import br.pucminas.navalha.modelo.dados.RelatorioComissoes;
import br.pucminas.navalha.modelo.entidades.Salao;
import br.pucminas.navalha.modelo.entidades.StatusAgendamento;
import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.navalha.modelo.repositorios.AgendamentoRepository;
import br.pucminas.navalha.modelo.repositorios.ProfissionalRepository;
import br.pucminas.navalha.modelo.repositorios.SalaoRepository;
import br.pucminas.navalha.modelo.repositorios.ServicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.CONCLUIDO;
import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.FALTA;

/** RN12 and section 11.3: commission = percentage x (finished bookings + deposits retained by no-shows). */
@Service
public class CalculadoraComissao {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    public record ServicoDoRelatorio(long id, String nome) {
    }

    public record Participante(long id, String nome, BigDecimal percentual) {
    }

    public record Atendimento(long profissionalId, long servicoId, StatusAgendamento status, BigDecimal preco,
                              BigDecimal sinal) {
    }

    private final SalaoRepository saloes;
    private final ServicoRepository servicos;
    private final ProfissionalRepository profissionais;
    private final AgendamentoRepository agendamentos;
    private final Clock relogio;

    public CalculadoraComissao(SalaoRepository saloes, ServicoRepository servicos,
                               ProfissionalRepository profissionais, AgendamentoRepository agendamentos,
                               Clock relogio) {
        this.saloes = saloes;
        this.servicos = servicos;
        this.profissionais = profissionais;
        this.agendamentos = agendamentos;
        this.relogio = relogio;
    }

    /**
     * The month is taken in the salon's time zone; without one, the current month. Only the manager sees
     * commissions (section 18).
     */
    @Transactional(readOnly = true)
    public RelatorioComissoes doMes(Operador operador, YearMonth mesPedido) {
        operador.exigirGerente();
        Salao salao = saloes.findById(operador.salaoId()).orElseThrow(() -> new RecursoNaoEncontradoException("Salão"));
        ZoneId zona = salao.zona();
        YearMonth mes = mesPedido != null ? mesPedido : YearMonth.from(LocalDate.ofInstant(relogio.instant(), zona));
        Instant desde = mes.atDay(1).atStartOfDay(zona).toInstant();
        Instant ate = mes.plusMonths(1).atDay(1).atStartOfDay(zona).toInstant();
        return calcular(mes,
                servicos.findBySalaoIdOrderById(salao.getId()).stream()
                        .map(s -> new ServicoDoRelatorio(s.getId(), s.getNome())).toList(),
                profissionais.findBySalaoIdOrderById(salao.getId()).stream()
                        .map(p -> new Participante(p.getId(), p.getNome(), p.getPercentualComissao())).toList(),
                agendamentos.doSalaoNoPeriodo(salao.getId(), Set.of(CONCLUIDO, FALTA), desde, ate).stream()
                        .map(a -> new Atendimento(a.getProfissional().getId(), a.getServico().getId(), a.getStatus(),
                                a.getPreco(), a.getSinal())).toList());
    }

    public static RelatorioComissoes calcular(YearMonth mes, List<ServicoDoRelatorio> servicos,
                                              List<Participante> profissionais, List<Atendimento> atendimentos) {
        List<ComissaoProfissional> linhas = profissionais.stream()
                .map(p -> linha(p, servicos, atendimentos.stream().filter(a -> a.profissionalId() == p.id()).toList()))
                .toList();
        BigDecimal total = linhas.stream().map(ComissaoProfissional::comissao).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new RelatorioComissoes(mes, servicos.stream().map(ServicoDoRelatorio::nome).toList(), linhas, total);
    }

    private static ComissaoProfissional linha(Participante profissional, List<ServicoDoRelatorio> servicos,
                                              List<Atendimento> doProfissional) {
        List<Atendimento> concluidos = doProfissional.stream().filter(a -> a.status() == CONCLUIDO).toList();
        List<Long> quantidades = servicos.stream()
                .map(s -> concluidos.stream().filter(a -> a.servicoId() == s.id()).count())
                .toList();
        BigDecimal valorConcluido = soma(concluidos.stream().map(Atendimento::preco).toList());
        BigDecimal sinaisRetidos = soma(doProfissional.stream()
                .filter(a -> a.status() == FALTA).map(Atendimento::sinal).toList());
        BigDecimal base = valorConcluido.add(sinaisRetidos);
        BigDecimal comissao = base.multiply(profissional.percentual()).divide(CEM, 2, RoundingMode.HALF_UP);
        return new ComissaoProfissional(profissional.nome(), quantidades, valorConcluido, sinaisRetidos, base,
                profissional.percentual(), comissao);
    }

    private static BigDecimal soma(List<BigDecimal> valores) {
        return valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
