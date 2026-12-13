package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.HistoricoAtendimento;
import br.pucminas.plantao.modelo.dados.HistoricoAtendimento.AcaoRegistrada;
import br.pucminas.plantao.modelo.dados.HistoricoAtendimento.ChamadaRegistrada;
import br.pucminas.plantao.modelo.dados.HistoricoAtendimento.ReclassificacaoRegistrada;
import br.pucminas.plantao.modelo.dados.HistoricoAtendimento.TriagemRegistrada;
import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Consultorio;
import br.pucminas.plantao.modelo.entidades.Paciente;
import br.pucminas.plantao.modelo.entidades.Triagem;
import br.pucminas.plantao.modelo.entidades.Usuario;
import br.pucminas.plantao.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.plantao.modelo.repositorios.AtendimentoRepository;
import br.pucminas.plantao.modelo.repositorios.ChamadaRepository;
import br.pucminas.plantao.modelo.repositorios.ConsultorioRepository;
import br.pucminas.plantao.modelo.repositorios.EventoAuditoriaRepository;
import br.pucminas.plantao.modelo.repositorios.UsuarioRepository;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * RF11: the full history of a visit, for the coordinator. Opening it shows sensitive data, so the opening itself
 * goes to the audit trail (LGPD).
 */
@Service
@Transactional
@RolesAllowed("COORDENADOR")
public class ServicoHistorico {

    private final AtendimentoRepository atendimentos;
    private final ChamadaRepository chamadas;
    private final ConsultorioRepository consultorios;
    private final EventoAuditoriaRepository eventos;
    private final UsuarioRepository usuarios;
    private final Auditoria auditoria;

    public ServicoHistorico(AtendimentoRepository atendimentos, ChamadaRepository chamadas,
                            ConsultorioRepository consultorios, EventoAuditoriaRepository eventos,
                            UsuarioRepository usuarios, Auditoria auditoria) {
        this.atendimentos = atendimentos;
        this.chamadas = chamadas;
        this.consultorios = consultorios;
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.auditoria = auditoria;
    }

    public HistoricoAtendimento historico(UUID atendimentoId) {
        Atendimento atendimento = atendimentos.comPaciente(atendimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atendimento não encontrado"));
        auditoria.registrar(atendimentoId, "CONSULTA_HISTORICO", Map.of());
        Paciente paciente = atendimento.getPaciente();
        return new HistoricoAtendimento(atendimento.getSenha(), paciente.getNome(), paciente.getNomeSocial(),
                paciente.getCpf(), paciente.getNascimento(), atendimento.getChegada(),
                atendimento.getStatus().name(),
                atendimento.getDesfecho() == null ? null : atendimento.getDesfecho().rotulo(),
                triagem(atendimento.getTriagem()), reclassificacoes(atendimento), chamadas(atendimentoId),
                acoes(atendimentoId));
    }

    private static TriagemRegistrada triagem(Triagem triagem) {
        return triagem == null ? null : new TriagemRegistrada(triagem.getQueixaPrincipal(), triagem.getSinais(),
                triagem.getCor(), triagem.getEnfermeiro(), triagem.getConcluidaEm());
    }

    private static List<ReclassificacaoRegistrada> reclassificacoes(Atendimento atendimento) {
        return atendimento.getReclassificacoes().stream()
                .map(r -> new ReclassificacaoRegistrada(r.getCorDe(), r.getCorPara(), r.getJustificativa(),
                        r.getEnfermeiro(), r.getEm()))
                .toList();
    }

    private List<ChamadaRegistrada> chamadas(UUID atendimentoId) {
        Map<UUID, String> nomes = consultorios.findAll().stream()
                .collect(Collectors.toMap(Consultorio::getId, Consultorio::getNome));
        return chamadas.findByAtendimentoIdOrderByEm(atendimentoId).stream()
                .map(c -> new ChamadaRegistrada(nomes.get(c.getConsultorioId()), c.getTentativa(), c.getMedico(),
                        c.getMotivoForaDaOrdem(), c.getEm()))
                .toList();
    }

    private List<AcaoRegistrada> acoes(UUID atendimentoId) {
        Map<UUID, String> nomes = usuarios.findAll().stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNome));
        return eventos.findByAtendimentoIdOrderByEm(atendimentoId).stream()
                .map(e -> new AcaoRegistrada(e.getAcao(),
                        e.getUsuarioId() == null ? "Sistema" : nomes.get(e.getUsuarioId()), e.getEm()))
                .toList();
    }
}
