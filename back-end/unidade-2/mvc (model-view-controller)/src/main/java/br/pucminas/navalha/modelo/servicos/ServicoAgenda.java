package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.NavalhaProperties;
import br.pucminas.navalha.modelo.dados.AgendaDoDia;
import br.pucminas.navalha.modelo.dados.AgendamentoCriado;
import br.pucminas.navalha.modelo.dados.DadosCliente;
import br.pucminas.navalha.modelo.dados.DadosEmail;
import br.pucminas.navalha.modelo.dados.HorarioLivre;
import br.pucminas.navalha.modelo.dados.HorariosDoDia;
import br.pucminas.navalha.modelo.dados.LinhaAgenda;
import br.pucminas.navalha.modelo.dados.OpcaoProfissional;
import br.pucminas.navalha.modelo.dados.OpcaoServico;
import br.pucminas.navalha.modelo.dados.Operador;
import br.pucminas.navalha.modelo.dados.PaginaSalao;
import br.pucminas.navalha.modelo.dados.PedidoAgendamento;
import br.pucminas.navalha.modelo.dados.PedidoEncaixe;
import br.pucminas.navalha.modelo.dados.ResultadoPagamento;
import br.pucminas.navalha.modelo.dados.ResumoAgendamento;
import br.pucminas.navalha.modelo.dados.ResumoCancelamento;
import br.pucminas.navalha.modelo.dados.ResumoConfirmacao;
import br.pucminas.navalha.modelo.entidades.Agendamento;
import br.pucminas.navalha.modelo.entidades.Bloqueio;
import br.pucminas.navalha.modelo.entidades.Cliente;
import br.pucminas.navalha.modelo.entidades.PagamentoSinal;
import br.pucminas.navalha.modelo.entidades.Profissional;
import br.pucminas.navalha.modelo.entidades.ResultadoCancelamento;
import br.pucminas.navalha.modelo.entidades.Salao;
import br.pucminas.navalha.modelo.entidades.Servico;
import br.pucminas.navalha.modelo.entidades.StatusAgendamento;
import br.pucminas.navalha.modelo.eventos.AgendamentoCancelado;
import br.pucminas.navalha.modelo.eventos.AgendamentoConfirmado;
import br.pucminas.navalha.modelo.excecoes.AcessoNegadoException;
import br.pucminas.navalha.modelo.excecoes.AntecedenciaInsuficienteException;
import br.pucminas.navalha.modelo.excecoes.ForaDaJanelaException;
import br.pucminas.navalha.modelo.excecoes.HorarioIndisponivelException;
import br.pucminas.navalha.modelo.excecoes.HorarioOcupadoException;
import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.repositorios.AgendamentoRepository;
import br.pucminas.navalha.modelo.repositorios.BloqueioRepository;
import br.pucminas.navalha.modelo.repositorios.ClienteRepository;
import br.pucminas.navalha.modelo.repositorios.PagamentoSinalRepository;
import br.pucminas.navalha.modelo.repositorios.ProfissionalRepository;
import br.pucminas.navalha.modelo.repositorios.SalaoRepository;
import br.pucminas.navalha.modelo.repositorios.ServicoRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.AGUARDANDO_SINAL;
import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.CONCLUIDO;
import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.CONFIRMADO;
import static br.pucminas.navalha.modelo.entidades.StatusAgendamento.FALTA;

/**
 * Section 8.2: the model's entry point for the controllers. Each user action is one method, with its transaction.
 * It knows nothing about HTTP or HTML: it returns plain data records and throws business exceptions.
 */
@Service
public class ServicoAgenda {

    /** RN05: what counts as "booked on the day" when choosing the least busy professional. */
    private static final Set<StatusAgendamento> MARCADOS = Set.of(AGUARDANDO_SINAL, CONFIRMADO, CONCLUIDO);
    /** Section 9.1: the day's agenda leaves out cancelled and expired bookings. */
    private static final Set<StatusAgendamento> NA_AGENDA = Set.of(AGUARDANDO_SINAL, CONFIRMADO, CONCLUIDO, FALTA);
    /** Section 8.4: the name of the exclusion constraint that refuses overlapping bookings. */
    private static final String RESTRICAO_SOBREPOSICAO = "agendamento_sem_sobreposicao";

    private final SalaoRepository saloes;
    private final ServicoRepository servicos;
    private final ProfissionalRepository profissionais;
    private final BloqueioRepository bloqueios;
    private final ClienteRepository clientes;
    private final AgendamentoRepository agendamentos;
    private final PagamentoSinalRepository pagamentos;
    private final CalculadoraHorarios calculadora;
    private final PoliticaFaltas politicaFaltas;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;
    private final Duration prazoSinal;
    private final Duration antecedenciaLembrete;

    public ServicoAgenda(SalaoRepository saloes, ServicoRepository servicos, ProfissionalRepository profissionais,
                         BloqueioRepository bloqueios, ClienteRepository clientes,
                         AgendamentoRepository agendamentos, PagamentoSinalRepository pagamentos,
                         CalculadoraHorarios calculadora, PoliticaFaltas politicaFaltas,
                         ApplicationEventPublisher eventos, Clock relogio, NavalhaProperties propriedades) {
        this.saloes = saloes;
        this.servicos = servicos;
        this.profissionais = profissionais;
        this.bloqueios = bloqueios;
        this.clientes = clientes;
        this.agendamentos = agendamentos;
        this.pagamentos = pagamentos;
        this.calculadora = calculadora;
        this.politicaFaltas = politicaFaltas;
        this.eventos = eventos;
        this.relogio = relogio;
        this.prazoSinal = Duration.ofMinutes(propriedades.sinal().prazoMinutos());
        this.antecedenciaLembrete = Duration.ofHours(propriedades.lembreteHorasAntes());
    }

    // ---------------------------------------------------------------- public page

    @Transactional(readOnly = true)
    public PaginaSalao paginaPublica(String slug) {
        Salao salao = salao(slug);
        LocalDate hoje = hoje(salao);
        return new PaginaSalao(salao.getSlug(), salao.getNome(), opcoesDeServico(salao), opcoesDeProfissional(salao),
                hoje, hoje.plusDays(salao.getJanelaDias()));
    }

    /** RF06, RN02 to RN05: the free starts of the day; with "any professional" the lists are merged. */
    @Transactional(readOnly = true)
    public HorariosDoDia horariosDoDia(String slug, long servicoId, Long profissionalId, LocalDate dia) {
        Salao salao = salao(slug);
        Servico servico = servicoAtivo(salao, servicoId);
        List<Profissional> candidatos = candidatos(salao, servico, profissionalId);
        if (!dentroDaJanela(salao, dia)) {
            return HorariosDoDia.recusado(dia, new ForaDaJanelaException(salao.getJanelaDias()).getMessage());
        }
        Map<Long, DiaDeTrabalho> dias = diasDeTrabalho(salao, candidatos, dia);
        Instant minimo = inicioMinimoPublico(salao);
        TreeMap<LocalTime, List<String>> porHora = new TreeMap<>();
        for (Profissional profissional : candidatos) {
            for (LocalTime hora : calculadora.livres(dias.get(profissional.getId()), servico.duracao(), minimo)) {
                porHora.computeIfAbsent(hora, h -> new ArrayList<>()).add(profissional.getNome());
            }
        }
        List<HorarioLivre> horarios = porHora.entrySet().stream()
                .map(e -> new HorarioLivre(e.getKey(), List.copyOf(e.getValue())))
                .toList();
        return new HorariosDoDia(dia, horarios, null);
    }

    @Transactional(readOnly = true)
    public ResumoConfirmacao resumoParaConfirmar(String slug, long servicoId, Long profissionalId, LocalDateTime inicio) {
        Salao salao = salao(slug);
        Servico servico = servicoAtivo(salao, servicoId);
        String profissional = profissionalId == null
                ? "Qualquer profissional"
                : profissionalAtivoQueFaz(salao, servico, profissionalId).getNome();
        return new ResumoConfirmacao(salao.getSlug(), salao.getNome(), servico.getId(), servico.getNome(),
                servico.getDuracaoMin(), profissionalId, profissional, inicio, servico.getPreco(),
                politicaFaltas.valorSinal(servico.getPreco()), politicaFaltas.percentualSinal());
    }

    /**
     * RF07: books the slot. Rule errors (notice, window, slot taken) come as exceptions; the database has the last
     * word on overlaps (section 11.4).
     */
    @Transactional
    public AgendamentoCriado agendar(PedidoAgendamento pedido) {
        Salao salao = salao(pedido.slug());
        Servico servico = servicoAtivo(salao, pedido.servicoId());
        List<Profissional> candidatos = candidatos(salao, servico, pedido.profissionalId());
        Instant minimo = inicioMinimoPublico(salao);
        validarInicio(salao, pedido.inicio(), minimo);
        Profissional profissional = escolherProfissional(salao, servico, candidatos, pedido.inicio(), minimo);
        Cliente cliente = cliente(salao, pedido.cliente());
        Agendamento agendamento = gravar(new Agendamento(profissional, servico, cliente,
                instante(salao, pedido.inicio()), sinalDevido(cliente, servico), agora()));
        if (agendamento.exigeSinal()) {
            pagamentos.save(new PagamentoSinal(agendamento));
        } else {
            eventos.publishEvent(new AgendamentoConfirmado(agendamento.getId()));
        }
        return new AgendamentoCriado(agendamento.getId(), agendamento.exigeSinal());
    }

    @Transactional(readOnly = true)
    public ResumoAgendamento resumoDoAgendamento(String slug, long id) {
        Salao salao = salao(slug);
        Agendamento a = agendamentos.doSalao(id, salao.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Agendamento"));
        String idPix = pagamentos.findByAgendamentoId(id).map(PagamentoSinal::getIdPix).orElse(null);
        LocalDateTime prazo = a.exigeSinal() ? local(salao, a.prazoDoSinal(prazoSinal)) : null;
        return new ResumoAgendamento(a.getId(), salao.getSlug(), salao.getNome(), a.getServico().getNome(),
                a.getProfissional().getNome(), a.getCliente().primeiroNome(), a.getCliente().getEmail(),
                local(salao, a.getInicio()), a.getPreco(), a.getSinal(), a.valorAPagarNoSalao(), a.getStatus(),
                idPix, prazo);
    }

    // ---------------------------------------------------------------- deposit

    /** RF08 and RN10: the PIX provider says the deposit was paid. Repeated notices change nothing. */
    @Transactional
    public ResultadoPagamento confirmarSinal(String idPix, BigDecimal valor) {
        PagamentoSinal pagamento = pagamentos.findByIdPix(idPix)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pagamento"));
        if (pagamento.estaPago()) {
            return ResultadoPagamento.JA_PAGO;
        }
        if (!pagamento.confereValor(valor)) {
            throw new RegraNegocioException("O valor pago é diferente do sinal cobrado.");
        }
        pagamento.registrarPagamento(agora());
        Agendamento agendamento = pagamento.getAgendamento();
        if (agendamento.getStatus() != AGUARDANDO_SINAL) {
            return ResultadoPagamento.PAGO_APOS_EXPIRAR;
        }
        agendamento.confirmarSinal();
        eventos.publishEvent(new AgendamentoConfirmado(agendamento.getId()));
        return ResultadoPagamento.CONFIRMADO;
    }

    /** RN10: bookings whose deposit was not paid in time expire, and their slots are free again. */
    @Transactional
    public int expirarSinaisVencidos() {
        Instant agora = agora();
        List<Agendamento> vencidos = agendamentos.aguardandoSinalCriadosAte(agora.minus(prazoSinal));
        vencidos.forEach(a -> a.expirarSinal(agora, prazoSinal));
        return vencidos.size();
    }

    // ---------------------------------------------------------------- cancellation by the client

    @Transactional(readOnly = true)
    public ResumoCancelamento resumoCancelamento(String token) {
        return agendamentos.findByTokenCancelamento(token)
                .map(a -> resumoCancelamento(token, a))
                .orElseGet(() -> ResumoCancelamento.invalido(token));
    }

    /** RF09, RN07 and RN08. The link is single use: a second call finds the booking no longer active. */
    @Transactional
    public ResultadoCancelamento cancelar(String token) {
        Agendamento agendamento = agendamentos.findByTokenCancelamento(token)
                .orElseThrow(() -> new RegraNegocioException("Este agendamento não pode mais ser cancelado."));
        ResultadoCancelamento resultado = agendamento.cancelarPeloCliente(agora());
        eventos.publishEvent(new AgendamentoCancelado(agendamento.getId()));
        return resultado;
    }

    private ResumoCancelamento resumoCancelamento(String token, Agendamento a) {
        Salao salao = a.getProfissional().getSalao();
        Instant agora = agora();
        return new ResumoCancelamento(true, token, salao.getNome(), salao.getSlug(), a.getServico().getNome(),
                a.getProfissional().getNome(), local(salao, a.getInicio()), a.getStatus(), a.podeSerCancelado(agora),
                a.getStatus() == AGUARDANDO_SINAL || a.podeCancelarSemCusto(agora), a.getSinal());
    }

    // ---------------------------------------------------------------- panel

    /**
     * RF10: a manager sees every active professional; a professional sees only their own column. Without a day,
     * today in the salon's time zone.
     */
    @Transactional(readOnly = true)
    public AgendaDoDia agendaDoDia(Operador operador, LocalDate diaPedido) {
        Salao salao = salaoDoOperador(operador);
        LocalDate dia = diaPedido != null ? diaPedido : hoje(salao);
        List<Profissional> visiveis = operador.gerente()
                ? profissionais.findBySalaoIdAndAtivoTrueOrderByNome(salao.getId())
                : List.of(profissionalDoOperador(operador));
        List<Long> ids = visiveis.stream().map(Profissional::getId).toList();
        Instant inicioDoDia = dia.atStartOfDay(salao.zona()).toInstant();
        Instant fimDoDia = dia.plusDays(1).atStartOfDay(salao.zona()).toInstant();
        List<Agendamento> doDia = agendamentos.queCruzam(ids, NA_AGENDA, inicioDoDia, fimDoDia);
        List<Bloqueio> bloqueiosDoDia = bloqueios.queCruzam(ids, inicioDoDia, fimDoDia);

        GradeDaAgenda grade = new GradeDaAgenda(dia, salao.zona(), agora());
        List<LocalTime> horas = grade.horas(visiveis, doDia);
        return new AgendaDoDia(dia, horas,
                visiveis.stream().map(p -> grade.coluna(p, horas, doDia, bloqueiosDoDia)).toList(),
                operador.gerente(), opcoesDeServico(salao), opcoesDeProfissional(salao));
    }

    /** RF11. */
    @Transactional
    public LinhaAgenda marcarConcluido(Operador operador, long agendamentoId) {
        Agendamento agendamento = agendamentoDoOperador(operador, agendamentoId);
        agendamento.marcarConcluido(agora());
        return linhaDaAgenda(agendamento);
    }

    /** RF11 and RN08. */
    @Transactional
    public LinhaAgenda marcarFalta(Operador operador, long agendamentoId) {
        Agendamento agendamento = agendamentoDoOperador(operador, agendamentoId);
        agendamento.marcarFalta(agora());
        return linhaDaAgenda(agendamento);
    }

    /** RF12: the manager fits a client in at the counter. No minimum notice (RN03) and no deposit. */
    @Transactional
    public long encaixar(Operador operador, PedidoEncaixe pedido) {
        operador.exigirGerente();
        Salao salao = salaoDoOperador(operador);
        Servico servico = servicoAtivo(salao, pedido.servicoId());
        Profissional profissional = profissionalAtivoQueFaz(salao, servico, pedido.profissionalId());
        Instant minimo = agora().truncatedTo(ChronoUnit.MINUTES).minus(Duration.ofMinutes(CalculadoraHorarios.GRADE_MINUTOS));
        validarInicio(salao, pedido.inicio(), minimo);
        escolherProfissional(salao, servico, List.of(profissional), pedido.inicio(), minimo);
        Cliente cliente = cliente(salao, pedido.cliente());
        Agendamento agendamento = gravar(new Agendamento(profissional, servico, cliente,
                instante(salao, pedido.inicio()), BigDecimal.ZERO, agora()));
        eventos.publishEvent(new AgendamentoConfirmado(agendamento.getId()));
        return agendamento.getId();
    }

    // ---------------------------------------------------------------- e-mails (RF14)

    /** Confirmed bookings that start within the reminder window and were booked before it began. */
    @Transactional(readOnly = true)
    public List<Long> lembretesPendentes() {
        Instant agora = agora();
        return agendamentos.confirmadosSemLembreteEntre(agora, agora.plus(antecedenciaLembrete)).stream()
                .filter(a -> a.getCriadoEm().isBefore(a.getInicio().minus(antecedenciaLembrete)))
                .map(Agendamento::getId)
                .toList();
    }

    @Transactional
    public void registrarLembrete(long agendamentoId) {
        agendamentos.findById(agendamentoId).ifPresent(a -> a.registrarLembrete(agora()));
    }

    @Transactional(readOnly = true)
    public DadosEmail dadosParaEmail(long agendamentoId) {
        Agendamento a = agendamentos.findById(agendamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Agendamento"));
        Salao salao = a.getProfissional().getSalao();
        return new DadosEmail(a.getId(), a.getCliente().getEmail(), a.getCliente().primeiroNome(), salao.getNome(),
                a.getServico().getNome(), a.getProfissional().getNome(), local(salao, a.getInicio()), a.getPreco(),
                a.getSinal(), a.valorAPagarNoSalao(), a.getStatus(), a.getTokenCancelamento());
    }

    // ---------------------------------------------------------------- rules shared by the actions

    /** RN01, RN03 and RN04. */
    private void validarInicio(Salao salao, LocalDateTime inicio, Instant minimo) {
        if (!dentroDaJanela(salao, inicio.toLocalDate())) {
            throw new ForaDaJanelaException(salao.getJanelaDias());
        }
        if (!CalculadoraHorarios.estaNaGrade(inicio.toLocalTime())) {
            throw new HorarioIndisponivelException();
        }
        if (instante(salao, inicio).isBefore(minimo)) {
            throw new AntecedenciaInsuficienteException(primeiroHorarioDaGrade(salao, minimo));
        }
    }

    /** RN02 and RN05: among the free candidates, the one with fewest bookings on the day, then by name. */
    private Profissional escolherProfissional(Salao salao, Servico servico, List<Profissional> candidatos,
                                              LocalDateTime inicio, Instant minimo) {
        LocalDate dia = inicio.toLocalDate();
        Map<Long, DiaDeTrabalho> dias = diasDeTrabalho(salao, candidatos, dia);
        Instant inicioDoDia = dia.atStartOfDay(salao.zona()).toInstant();
        Instant fimDoDia = dia.plusDays(1).atStartOfDay(salao.zona()).toInstant();
        return candidatos.stream()
                .filter(p -> calculadora.estaLivre(dias.get(p.getId()), servico.duracao(), inicio.toLocalTime(), minimo))
                .min(Comparator.<Profissional>comparingLong(
                                p -> agendamentos.contarNoPeriodo(p.getId(), MARCADOS, inicioDoDia, fimDoDia))
                        .thenComparing(Profissional::getNome))
                .orElseThrow(HorarioOcupadoException::new);
    }

    /** Section 11.4: the exclusion constraint refuses the second of two simultaneous bookings. */
    private Agendamento gravar(Agendamento agendamento) {
        try {
            return agendamentos.saveAndFlush(agendamento);
        } catch (DataIntegrityViolationException e) {
            String causa = String.valueOf(NestedExceptionUtils.getMostSpecificCause(e).getMessage());
            if (causa.contains(RESTRICAO_SOBREPOSICAO)) {
                throw new HorarioOcupadoException();
            }
            throw e;
        }
    }

    /** RN09: the deposit is due when the client has too many recent no-shows in this salon. */
    private BigDecimal sinalDevido(Cliente cliente, Servico servico) {
        Instant agora = agora();
        List<Instant> faltas = agendamentos.faltasDoClienteDesde(cliente.getId(), politicaFaltas.inicioDaJanela(agora));
        return politicaFaltas.exigeSinal(faltas, agora) ? politicaFaltas.valorSinal(servico.getPreco()) : BigDecimal.ZERO;
    }

    private Cliente cliente(Salao salao, DadosCliente dados) {
        Optional<Cliente> existente = clientes.findBySalaoIdAndEmail(salao.getId(), dados.email());
        existente.ifPresent(c -> c.atualizarContato(dados.nome(), dados.telefone()));
        return existente.orElseGet(() -> clientes.save(new Cliente(salao, dados.nome(), dados.email(), dados.telefone())));
    }

    /** Loads, in two queries, the active bookings and blocks of every candidate on the day. */
    private Map<Long, DiaDeTrabalho> diasDeTrabalho(Salao salao, List<Profissional> candidatos, LocalDate dia) {
        List<Long> ids = candidatos.stream().map(Profissional::getId).toList();
        Instant inicioDoDia = dia.atStartOfDay(salao.zona()).toInstant();
        Instant fimDoDia = dia.plusDays(1).atStartOfDay(salao.zona()).toInstant();
        Map<Long, List<Intervalo>> ocupados = new TreeMap<>();
        for (Agendamento a : agendamentos.queCruzam(ids, StatusAgendamento.ATIVOS, inicioDoDia, fimDoDia)) {
            ocupados.computeIfAbsent(a.getProfissional().getId(), id -> new ArrayList<>())
                    .add(new Intervalo(a.getInicio(), a.getFim()));
        }
        for (Bloqueio b : bloqueios.queCruzam(ids, inicioDoDia, fimDoDia)) {
            ocupados.computeIfAbsent(b.getProfissional().getId(), id -> new ArrayList<>())
                    .add(new Intervalo(b.getInicio(), b.getFim()));
        }
        return candidatos.stream().collect(Collectors.toMap(Profissional::getId, p -> new DiaDeTrabalho(dia,
                salao.zona(), jornadaDoDia(p, dia), ocupados.getOrDefault(p.getId(), List.of())), (a, b) -> a));
    }

    static Optional<JornadaDoDia> jornadaDoDia(Profissional profissional, LocalDate dia) {
        return profissional.jornadaDe(dia.getDayOfWeek())
                .map(j -> new JornadaDoDia(j.getInicio(), j.getFim(), j.getPausaInicio(), j.getPausaFim()));
    }

    private List<Profissional> candidatos(Salao salao, Servico servico, Long profissionalId) {
        if (profissionalId == null) {
            return profissionais.ativosQueFazem(servico.getId());
        }
        return List.of(profissionalAtivoQueFaz(salao, servico, profissionalId));
    }

    private Profissional profissionalAtivoQueFaz(Salao salao, Servico servico, long profissionalId) {
        return profissionais.findByIdAndSalaoId(profissionalId, salao.getId())
                .filter(Profissional::isAtivo)
                .filter(p -> p.faz(servico))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Profissional"));
    }

    private Servico servicoAtivo(Salao salao, long servicoId) {
        return servicos.findByIdAndSalaoId(servicoId, salao.getId())
                .filter(Servico::isAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Serviço"));
    }

    private Salao salao(String slug) {
        return saloes.findBySlug(slug).orElseThrow(() -> new RecursoNaoEncontradoException("Salão"));
    }

    private Salao salaoDoOperador(Operador operador) {
        return saloes.findById(operador.salaoId()).orElseThrow(AcessoNegadoException::new);
    }

    private Profissional profissionalDoOperador(Operador operador) {
        return profissionais.findByIdAndSalaoId(operador.profissionalId(), operador.salaoId())
                .orElseThrow(AcessoNegadoException::new);
    }

    /** Section 18: a booking of another salon, or of another professional, is out of reach (403). */
    private Agendamento agendamentoDoOperador(Operador operador, long agendamentoId) {
        Agendamento agendamento = agendamentos.findById(agendamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Agendamento"));
        Profissional profissional = agendamento.getProfissional();
        if (!profissional.getSalao().getId().equals(operador.salaoId()) || !operador.podeAtuarSobre(profissional.getId())) {
            throw new AcessoNegadoException();
        }
        return agendamento;
    }

    private LinhaAgenda linhaDaAgenda(Agendamento agendamento) {
        Salao salao = agendamento.getProfissional().getSalao();
        LocalDate dia = LocalDate.ofInstant(agendamento.getInicio(), salao.zona());
        return new GradeDaAgenda(dia, salao.zona(), agora()).linha(agendamento);
    }

    private List<OpcaoServico> opcoesDeServico(Salao salao) {
        return servicos.findBySalaoIdAndAtivoTrueOrderByNome(salao.getId()).stream()
                .map(s -> new OpcaoServico(s.getId(), s.getNome(), s.getDuracaoMin(), s.getPreco()))
                .toList();
    }

    private List<OpcaoProfissional> opcoesDeProfissional(Salao salao) {
        return profissionais.findBySalaoIdAndAtivoTrueOrderByNome(salao.getId()).stream()
                .map(p -> new OpcaoProfissional(p.getId(), p.getNome()))
                .toList();
    }

    /** RN04: from today to the end of the salon's window, in the salon's time zone. */
    private boolean dentroDaJanela(Salao salao, LocalDate dia) {
        LocalDate hoje = hoje(salao);
        return !dia.isBefore(hoje) && !dia.isAfter(hoje.plusDays(salao.getJanelaDias()));
    }

    /** RN03: the public page only offers starts at least one hour from now. */
    private Instant inicioMinimoPublico(Salao salao) {
        return agora().plus(salao.antecedenciaMinima());
    }

    private LocalTime primeiroHorarioDaGrade(Salao salao, Instant minimo) {
        LocalTime hora = LocalTime.ofInstant(minimo, salao.zona()).truncatedTo(ChronoUnit.MINUTES);
        int resto = hora.getMinute() % CalculadoraHorarios.GRADE_MINUTOS;
        boolean exato = resto == 0 && LocalTime.ofInstant(minimo, salao.zona()).getSecond() == 0;
        return exato ? hora : hora.plusMinutes(CalculadoraHorarios.GRADE_MINUTOS - resto);
    }

    private LocalDate hoje(Salao salao) {
        return LocalDate.ofInstant(agora(), salao.zona());
    }

    private static Instant instante(Salao salao, LocalDateTime local) {
        return local.atZone(salao.zona()).toInstant();
    }

    private static LocalDateTime local(Salao salao, Instant instante) {
        return LocalDateTime.ofInstant(instante, salao.zona());
    }

    private Instant agora() {
        return relogio.instant();
    }
}
