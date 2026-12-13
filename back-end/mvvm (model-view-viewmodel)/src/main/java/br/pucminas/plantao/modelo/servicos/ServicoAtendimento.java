package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.cifra.Cifrador;
import br.pucminas.plantao.modelo.dados.ChegadaRegistrada;
import br.pucminas.plantao.modelo.dados.DadosChegada;
import br.pucminas.plantao.modelo.dados.DadosTriagem;
import br.pucminas.plantao.modelo.dados.PacienteEncontrado;
import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.Desfecho;
import br.pucminas.plantao.modelo.entidades.Paciente;
import br.pucminas.plantao.modelo.entidades.Triagem;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.repositorios.AtendimentoRepository;
import br.pucminas.plantao.modelo.repositorios.PacienteRepository;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Arrival, triage, reclassification, walking out and the end of an emergency. Every command checks the profile
 * (section 18) and publishes its event inside the transaction; the bus delivers it after the commit.
 */
@Service
@Transactional
public class ServicoAtendimento {

    private final AtendimentoRepository atendimentos;
    private final PacienteRepository pacientes;
    private final Cifrador cifrador;
    private final Auditoria auditoria;
    private final UsuarioAtual usuarioAtual;
    private final Relogio relogio;
    private final ApplicationEventPublisher eventos;

    public ServicoAtendimento(AtendimentoRepository atendimentos, PacienteRepository pacientes, Cifrador cifrador,
                              Auditoria auditoria, UsuarioAtual usuarioAtual, Relogio relogio,
                              ApplicationEventPublisher eventos) {
        this.atendimentos = atendimentos;
        this.pacientes = pacientes;
        this.cifrador = cifrador;
        this.auditoria = auditoria;
        this.usuarioAtual = usuarioAtual;
        this.relogio = relogio;
        this.eventos = eventos;
    }

    @RolesAllowed({"RECEPCAO", "COORDENADOR"})
    @Transactional(readOnly = true)
    public Optional<PacienteEncontrado> buscarPorCpf(String cpf) {
        return pacientes.findByCpfHash(cifrador.hashDeBusca(Cpf.normalizar(cpf)))
                .map(p -> new PacienteEncontrado(p.getId(), p.getNome(), p.getNomeSocial(), p.getNascimento(),
                        p.getCns()));
    }

    /** RF01: a known CPF reuses the patient; otherwise a new patient is created. */
    @RolesAllowed({"RECEPCAO", "COORDENADOR"})
    public ChegadaRegistrada registrarChegada(DadosChegada dados) {
        Paciente paciente = pacienteDaChegada(dados);
        LocalDate hoje = relogio.hoje();
        Atendimento atendimento = atendimentos.save(
                Atendimento.chegada(paciente, proximaSenha(hoje), hoje, relogio.agora()));
        auditoria.registrar(atendimento.getId(), "CHEGADA", Map.of("senha", atendimento.getSenha()));
        eventos.publishEvent(new EventoFila.PacienteChegou(atendimento.getId()));
        return new ChegadaRegistrada(atendimento.getId(), atendimento.getSenha());
    }

    /** RF02 and RN02. */
    @RolesAllowed({"ENFERMEIRO", "COORDENADOR"})
    public void classificar(UUID atendimentoId, DadosTriagem dados) {
        exigirQueixa(dados.queixa());
        if (dados.cor() == null) {
            throw new RegraNegocioException("Escolha a cor da classificação");
        }
        Atendimento atendimento = buscar(atendimentoId);
        Triagem triagem = new Triagem(dados.queixa().trim(), dados.sinais(), dados.cor(),
                usuarioAtual.atual().nome(), relogio.agora());
        atendimento.classificar(triagem, relogio.agora());
        auditoria.registrar(atendimentoId, "CLASSIFICACAO", Map.of("cor", dados.cor().name()));
        eventos.publishEvent(new EventoFila.PacienteClassificado(atendimentoId));
    }

    /** RF03, RN06 to RN08. */
    @RolesAllowed({"ENFERMEIRO", "COORDENADOR"})
    public void reclassificar(UUID atendimentoId, Cor nova, String justificativa) {
        if (nova == null) {
            throw new RegraNegocioException("Escolha a nova cor");
        }
        Atendimento atendimento = buscar(atendimentoId);
        Cor anterior = atendimento.getCor();
        atendimento.reclassificar(nova, justificativa, usuarioAtual.atual().nome(), relogio.agora());
        Map<String, Object> detalhe = new LinkedHashMap<>();
        detalhe.put("de", anterior.name());
        detalhe.put("para", nova.name());
        auditoria.registrar(atendimentoId, anterior == nova ? "REAVALIACAO" : "RECLASSIFICACAO", detalhe);
        eventos.publishEvent(new EventoFila.PacienteReclassificado(atendimentoId));
    }

    /** Section 14: the patient tells the staff they are leaving before being called. */
    @RolesAllowed({"RECEPCAO", "ENFERMEIRO", "COORDENADOR"})
    public void registrarEvasao(UUID atendimentoId) {
        buscar(atendimentoId).encerrar(Desfecho.EVASAO, relogio.agora());
        auditoria.registrar(atendimentoId, "EVASAO", Map.of());
        eventos.publishEvent(new EventoFila.AtendimentoEncerrado(atendimentoId));
    }

    /** Section 14: the outcome of a red patient, decided by the emergency room team. */
    @RolesAllowed({"MEDICO", "COORDENADOR"})
    public void encerrarEmergencia(UUID atendimentoId, Desfecho desfecho) {
        if (desfecho == Desfecho.EVASAO) {
            throw new RegraNegocioException("Escolha alta, internação ou transferência");
        }
        buscar(atendimentoId).encerrar(desfecho, relogio.agora());
        auditoria.registrar(atendimentoId, "ENCERRAMENTO", Map.of("desfecho", desfecho.name()));
        eventos.publishEvent(new EventoFila.AtendimentoEncerrado(atendimentoId));
    }

    private Paciente pacienteDaChegada(DadosChegada dados) {
        String cpf = dados.cpf() == null || dados.cpf().isBlank() ? null : Cpf.validar(dados.cpf());
        String cpfHash = cifrador.hashDeBusca(cpf);
        Optional<Paciente> conhecido = cpf == null ? Optional.empty() : pacientes.findByCpfHash(cpfHash);
        return conhecido.orElseGet(() -> pacientes.save(novoPaciente(dados, cpf, cpfHash)));
    }

    private static Paciente novoPaciente(DadosChegada dados, String cpf, String cpfHash) {
        if (dados.nome() == null || dados.nome().isBlank()) {
            throw new RegraNegocioException("Informe o nome do paciente");
        }
        return new Paciente(dados.nome().trim(), vazioComoNulo(dados.nomeSocial()), dados.nascimento(), cpf,
                cpfHash, vazioComoNulo(dados.cns()));
    }

    private String proximaSenha(LocalDate dia) {
        atendimentos.travarGeracaoDeSenhas();
        return "P%02d".formatted(atendimentos.countByDataPlantao(dia) + 1);
    }

    private Atendimento buscar(UUID atendimentoId) {
        return atendimentos.findById(atendimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atendimento não encontrado"));
    }

    private static void exigirQueixa(String queixa) {
        if (queixa == null || queixa.isBlank()) {
            throw new RegraNegocioException("Informe a queixa principal");
        }
    }

    private static String vazioComoNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
