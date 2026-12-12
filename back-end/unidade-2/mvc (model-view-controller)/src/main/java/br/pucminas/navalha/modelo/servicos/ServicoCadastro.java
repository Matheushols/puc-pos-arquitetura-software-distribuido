package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.modelo.dados.BloqueioCadastrado;
import br.pucminas.navalha.modelo.dados.DadosProfissional;
import br.pucminas.navalha.modelo.dados.DadosSalao;
import br.pucminas.navalha.modelo.dados.DadosServico;
import br.pucminas.navalha.modelo.dados.JornadaDia;
import br.pucminas.navalha.modelo.dados.JornadaSemana;
import br.pucminas.navalha.modelo.dados.NovoBloqueio;
import br.pucminas.navalha.modelo.dados.OpcaoProfissional;
import br.pucminas.navalha.modelo.dados.OpcaoServico;
import br.pucminas.navalha.modelo.dados.Operador;
import br.pucminas.navalha.modelo.dados.ProfissionalCadastrado;
import br.pucminas.navalha.modelo.dados.ServicoCadastrado;
import br.pucminas.navalha.modelo.entidades.Bloqueio;
import br.pucminas.navalha.modelo.entidades.Profissional;
import br.pucminas.navalha.modelo.entidades.Salao;
import br.pucminas.navalha.modelo.entidades.Servico;
import br.pucminas.navalha.modelo.excecoes.AcessoNegadoException;
import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.repositorios.BloqueioRepository;
import br.pucminas.navalha.modelo.repositorios.ProfissionalRepository;
import br.pucminas.navalha.modelo.repositorios.SalaoRepository;
import br.pucminas.navalha.modelo.repositorios.ServicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * RF01 to RF05: what the manager registers. Every method checks the profile and works only inside the manager's
 * own salon (section 18).
 */
@Service
public class ServicoCadastro {

    private final SalaoRepository saloes;
    private final ServicoRepository servicos;
    private final ProfissionalRepository profissionais;
    private final BloqueioRepository bloqueios;
    private final Clock relogio;

    public ServicoCadastro(SalaoRepository saloes, ServicoRepository servicos, ProfissionalRepository profissionais,
                           BloqueioRepository bloqueios, Clock relogio) {
        this.saloes = saloes;
        this.servicos = servicos;
        this.profissionais = profissionais;
        this.bloqueios = bloqueios;
        this.relogio = relogio;
    }

    // ---------------------------------------------------------------- salon (RF01)

    @Transactional(readOnly = true)
    public DadosSalao salao(Operador operador) {
        Salao salao = salaoDoGerente(operador);
        return new DadosSalao(salao.getNome(), salao.getSlug(), salao.zona().getId(),
                salao.getAntecedenciaMinimaMin(), salao.getJanelaDias());
    }

    @Transactional
    public void atualizarSalao(Operador operador, DadosSalao dados) {
        Salao salao = salaoDoGerente(operador);
        if (saloes.existsBySlugAndIdNot(dados.slug(), salao.getId())) {
            throw new RegraNegocioException("Este endereço já é usado por outro salão.");
        }
        salao.atualizar(dados.slug(), dados.nome(), zona(dados.fuso()), dados.antecedenciaMinimaMin(), dados.janelaDias());
    }

    // ---------------------------------------------------------------- services (RF02)

    @Transactional(readOnly = true)
    public List<ServicoCadastrado> servicos(Operador operador) {
        Salao salao = salaoDoGerente(operador);
        return servicos.findBySalaoIdOrderByNome(salao.getId()).stream().map(ServicoCadastro::cadastrado).toList();
    }

    @Transactional(readOnly = true)
    public ServicoCadastrado servico(Operador operador, long id) {
        return cadastrado(servicoDoSalao(operador, id));
    }

    @Transactional
    public long criarServico(Operador operador, DadosServico dados) {
        Salao salao = salaoDoGerente(operador);
        return servicos.save(new Servico(salao, dados.nome(), dados.duracaoMin(), dados.preco(), dados.ativo())).getId();
    }

    /** RN13: bookings already made keep the price they were booked with. */
    @Transactional
    public void atualizarServico(Operador operador, long id, DadosServico dados) {
        servicoDoSalao(operador, id).atualizar(dados.nome(), dados.duracaoMin(), dados.preco(), dados.ativo());
    }

    // ---------------------------------------------------------------- professionals (RF03)

    @Transactional(readOnly = true)
    public List<ProfissionalCadastrado> profissionais(Operador operador) {
        Salao salao = salaoDoGerente(operador);
        return profissionais.findBySalaoIdOrderByNome(salao.getId()).stream().map(ServicoCadastro::cadastrado).toList();
    }

    @Transactional(readOnly = true)
    public ProfissionalCadastrado profissional(Operador operador, long id) {
        return cadastrado(profissionalDoSalao(operador, id));
    }

    @Transactional
    public long criarProfissional(Operador operador, DadosProfissional dados) {
        Salao salao = salaoDoGerente(operador);
        Profissional novo = new Profissional(salao, dados.nome(), dados.percentualComissao(), dados.ativo(),
                servicosDoSalao(salao, dados.servicoIds()));
        return profissionais.save(novo).getId();
    }

    @Transactional
    public void atualizarProfissional(Operador operador, long id, DadosProfissional dados) {
        Profissional profissional = profissionalDoSalao(operador, id);
        profissional.atualizar(dados.nome(), dados.percentualComissao(), dados.ativo(),
                servicosDoSalao(profissional.getSalao(), dados.servicoIds()));
    }

    @Transactional(readOnly = true)
    public List<OpcaoServico> opcoesDeServico(Operador operador) {
        Salao salao = salaoDoGerente(operador);
        return servicos.findBySalaoIdOrderByNome(salao.getId()).stream()
                .map(s -> new OpcaoServico(s.getId(), s.getNome(), s.getDuracaoMin(), s.getPreco()))
                .toList();
    }

    // ---------------------------------------------------------------- weekly journey (RF04)

    @Transactional(readOnly = true)
    public JornadaSemana jornada(Operador operador, long profissionalId) {
        Profissional profissional = profissionalDoSalao(operador, profissionalId);
        List<JornadaDia> dias = Arrays.stream(DayOfWeek.values())
                .map(dia -> profissional.jornadaDe(dia)
                        .map(j -> new JornadaDia(dia, j.getInicio(), j.getFim(), j.getPausaInicio(), j.getPausaFim()))
                        .orElseGet(() -> new JornadaDia(dia, null, null, null, null)))
                .toList();
        return new JornadaSemana(profissional.getId(), profissional.getNome(), dias);
    }

    /** Bookings already made are kept; the new journey applies to the free slots from now on. */
    @Transactional
    public void salvarJornada(Operador operador, long profissionalId, List<JornadaDia> dias) {
        Profissional profissional = profissionalDoSalao(operador, profissionalId);
        for (JornadaDia dia : dias) {
            profissional.definirJornada(dia.dia(), dia.inicio(), dia.fim(), dia.pausaInicio(), dia.pausaFim());
        }
    }

    // ---------------------------------------------------------------- blocks (RF05)

    @Transactional(readOnly = true)
    public List<BloqueioCadastrado> bloqueiosFuturos(Operador operador) {
        Salao salao = salaoDoGerente(operador);
        ZoneId zona = salao.zona();
        return bloqueios.doSalaoAPartirDe(salao.getId(), relogio.instant()).stream()
                .map(b -> new BloqueioCadastrado(b.getId(), b.getProfissional().getNome(),
                        LocalDateTime.ofInstant(b.getInicio(), zona), LocalDateTime.ofInstant(b.getFim(), zona),
                        b.getMotivo()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OpcaoProfissional> opcoesDeProfissional(Operador operador) {
        Salao salao = salaoDoGerente(operador);
        return profissionais.findBySalaoIdOrderByNome(salao.getId()).stream()
                .map(p -> new OpcaoProfissional(p.getId(), p.getNome()))
                .toList();
    }

    /** Bookings already inside the period stay; the block only removes free slots. */
    @Transactional
    public long criarBloqueio(Operador operador, NovoBloqueio dados) {
        Profissional profissional = profissionalDoSalao(operador, dados.profissionalId());
        ZoneId zona = profissional.getSalao().zona();
        Bloqueio bloqueio = new Bloqueio(profissional, dados.inicio().atZone(zona).toInstant(),
                dados.fim().atZone(zona).toInstant(), dados.motivo());
        return bloqueios.save(bloqueio).getId();
    }

    @Transactional
    public void removerBloqueio(Operador operador, long id) {
        Salao salao = salaoDoGerente(operador);
        Bloqueio bloqueio = bloqueios.doSalao(id, salao.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Bloqueio"));
        bloqueios.delete(bloqueio);
    }

    // ---------------------------------------------------------------- helpers

    private Salao salaoDoGerente(Operador operador) {
        operador.exigirGerente();
        return saloes.findById(operador.salaoId()).orElseThrow(AcessoNegadoException::new);
    }

    private Servico servicoDoSalao(Operador operador, long id) {
        Salao salao = salaoDoGerente(operador);
        return servicos.findByIdAndSalaoId(id, salao.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Serviço"));
    }

    private Profissional profissionalDoSalao(Operador operador, long id) {
        Salao salao = salaoDoGerente(operador);
        return profissionais.findByIdAndSalaoId(id, salao.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Profissional"));
    }

    /** Only services of the same salon can be linked; unknown ids are refused, not ignored. */
    private Set<Servico> servicosDoSalao(Salao salao, Set<Long> ids) {
        Map<Long, Servico> doSalao = servicos.findBySalaoIdOrderByNome(salao.getId()).stream()
                .collect(Collectors.toMap(Servico::getId, Function.identity()));
        if (!doSalao.keySet().containsAll(ids)) {
            throw new RecursoNaoEncontradoException("Serviço");
        }
        return new HashSet<>(ids.stream().map(doSalao::get).toList());
    }

    private static ZoneId zona(String fuso) {
        try {
            return ZoneId.of(fuso);
        } catch (DateTimeException e) {
            throw new RegraNegocioException("Fuso horário desconhecido: " + fuso);
        }
    }

    private static ServicoCadastrado cadastrado(Servico s) {
        return new ServicoCadastrado(s.getId(), s.getNome(), s.getDuracaoMin(), s.getPreco(), s.isAtivo());
    }

    private static ProfissionalCadastrado cadastrado(Profissional p) {
        List<Servico> feitos = p.getServicos().stream().sorted(Comparator.comparing(Servico::getNome)).toList();
        return new ProfissionalCadastrado(p.getId(), p.getNome(), p.getPercentualComissao(), p.isAtivo(),
                feitos.stream().map(Servico::getId).collect(Collectors.toSet()),
                feitos.stream().map(Servico::getNome).toList());
    }
}
