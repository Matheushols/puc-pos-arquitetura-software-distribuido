package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.AtendimentoChamado;
import br.pucminas.plantao.modelo.dados.ChamadaRecente;
import br.pucminas.plantao.modelo.dados.IndicadoresPlantao;
import br.pucminas.plantao.modelo.dados.ItemEmergencia;
import br.pucminas.plantao.modelo.dados.ItemFila;
import br.pucminas.plantao.modelo.dados.ItemTriagem;
import br.pucminas.plantao.modelo.dados.PacienteNoConsultorio;
import br.pucminas.plantao.modelo.dados.SituacaoConsultorio;
import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Consultorio;
import br.pucminas.plantao.modelo.entidades.StatusAtendimento;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.repositorios.AtendimentoRepository;
import br.pucminas.plantao.modelo.repositorios.ChamadaRepository;
import br.pucminas.plantao.modelo.repositorios.ConsultorioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.AGUARDANDO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.AGUARDANDO_TRIAGEM;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.CHAMADO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.EM_ATENDIMENTO;
import static br.pucminas.plantao.modelo.entidades.StatusAtendimento.SALA_DE_EMERGENCIA;

/**
 * The state the screens show, read from the model as plain records. The ViewModels call these after every event;
 * nothing here changes data.
 */
@Service
@Transactional(readOnly = true)
public class ConsultasDoPlantao {

    private final AtendimentoRepository atendimentos;
    private final ConsultorioRepository consultorios;
    private final ChamadaRepository chamadas;
    private final OrdenadorFila ordenador;
    private final PoliticaTempoAlvo politica;
    private final CalculadoraIndicadores calculadora;
    private final Relogio relogio;

    public ConsultasDoPlantao(AtendimentoRepository atendimentos, ConsultorioRepository consultorios,
                              ChamadaRepository chamadas, OrdenadorFila ordenador, PoliticaTempoAlvo politica,
                              CalculadoraIndicadores calculadora, Relogio relogio) {
        this.atendimentos = atendimentos;
        this.consultorios = consultorios;
        this.chamadas = chamadas;
        this.ordenador = ordenador;
        this.politica = politica;
        this.calculadora = calculadora;
        this.relogio = relogio;
    }

    /** RN01: the queue in the order patients will be called. */
    public List<ItemFila> filaAtual() {
        return ordenador.ordenar(porStatus(AGUARDANDO)).stream().map(ConsultasDoPlantao::itemFila).toList();
    }

    /** RN06: waiting patients past the target who were not reassessed since. */
    public List<ItemFila> alertasDeReavaliacao() {
        Instant agora = relogio.agora();
        return ordenador.ordenar(porStatus(AGUARDANDO)).stream()
                .filter(atendimento -> politica.precisaReavaliar(atendimento, agora))
                .map(ConsultasDoPlantao::itemFila)
                .toList();
    }

    public List<ItemEmergencia> salaDeEmergencia() {
        return porStatus(SALA_DE_EMERGENCIA).stream()
                .sorted(Comparator.comparing(Atendimento::getEntradaNaCor))
                .map(a -> new ItemEmergencia(a.getId(), a.getSenha(), a.getPaciente().nomeExibicao(),
                        a.getEntradaNaCor()))
                .toList();
    }

    public List<ItemTriagem> aguardandoTriagem() {
        return porStatus(AGUARDANDO_TRIAGEM).stream()
                .sorted(Comparator.comparing(Atendimento::getChegada).thenComparing(Atendimento::getSenha))
                .map(a -> new ItemTriagem(a.getId(), a.getSenha(), a.getPaciente().nomeExibicao(), a.getChegada()))
                .toList();
    }

    public List<SituacaoConsultorio> consultorios() {
        Map<UUID, Atendimento> nosConsultorios = porStatus(CHAMADO, EM_ATENDIMENTO).stream()
                .collect(Collectors.toMap(Atendimento::getId, Function.identity()));
        return consultorios.findAllByOrderByNome().stream()
                .map(consultorio -> situacao(consultorio, nosConsultorios.get(consultorio.getAtendimentoAtual())))
                .toList();
    }

    /** RF09: the latest calls, newest first, with nothing but the ticket and the room. */
    public List<ChamadaRecente> ultimasChamadas() {
        Map<UUID, String> nomes = consultorios.findAll().stream()
                .collect(Collectors.toMap(Consultorio::getId, Consultorio::getNome));
        return chamadas.findTop6ByOrderByEmDesc().stream()
                .map(chamada -> new ChamadaRecente(senhaDe(chamada.getAtendimentoId()),
                        nomes.get(chamada.getConsultorioId()), chamada.getEm()))
                .toList();
    }

    /** RN12: the indicators of a shift day. */
    public IndicadoresPlantao indicadores(LocalDate dia) {
        List<AtendimentoChamado> chamados = atendimentos.chamadosNoDia(dia).stream()
                .map(a -> new AtendimentoChamado(a.getSenha(), a.getCor(), a.getTriagem().getConcluidaEm(),
                        a.getEntradaNaCor(), a.getChamadoEm()))
                .toList();
        return calculadora.calcular(dia, chamados);
    }

    public LocalDate hoje() {
        return relogio.hoje();
    }

    private List<Atendimento> porStatus(StatusAtendimento... status) {
        return atendimentos.comPacientePorStatus(List.of(status));
    }

    private String senhaDe(UUID atendimentoId) {
        return atendimentos.findById(atendimentoId).map(Atendimento::getSenha).orElse("?");
    }

    private static ItemFila itemFila(Atendimento a) {
        return new ItemFila(a.getId(), a.getSenha(), a.getPaciente().nomeExibicao(), a.getCor(),
                a.getTriagem().getQueixaPrincipal(), a.getEntradaNaCor(), a.getTriagem().getConcluidaEm());
    }

    private static SituacaoConsultorio situacao(Consultorio consultorio, Atendimento atendimento) {
        PacienteNoConsultorio paciente = atendimento == null ? null : new PacienteNoConsultorio(
                atendimento.getId(), atendimento.getSenha(), atendimento.getPaciente().nomeExibicao(),
                atendimento.getStatus(), atendimento.getChamadoEm(), atendimento.getUltimaChamadaEm(),
                atendimento.getTentativasDeChamada());
        return new SituacaoConsultorio(consultorio.getId(), consultorio.getNome(), consultorio.getEstado(),
                paciente);
    }
}
