package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Chamada;
import br.pucminas.plantao.modelo.entidades.Consultorio;
import br.pucminas.plantao.modelo.entidades.Desfecho;
import br.pucminas.plantao.modelo.entidades.EstadoConsultorio;
import br.pucminas.plantao.modelo.entidades.RegrasDeChamada;
import br.pucminas.plantao.modelo.entidades.StatusAtendimento;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.repositorios.AtendimentoRepository;
import br.pucminas.plantao.modelo.repositorios.ChamadaRepository;
import br.pucminas.plantao.modelo.repositorios.ConsultorioRepository;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * RF06, RF07, RN09 and RN10: calling patients to a room, and what happens in the room. Each command runs in its
 * own transaction; calling the next patient tries once more when another room took the same patient (11.3).
 */
@Service
public class ServicoChamadas {

    private final AtendimentoRepository atendimentos;
    private final ConsultorioRepository consultorios;
    private final ChamadaRepository chamadas;
    private final OrdenadorFila ordenador;
    private final RegrasDeChamada regras;
    private final Auditoria auditoria;
    private final UsuarioAtual usuarioAtual;
    private final Relogio relogio;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transacao;

    public ServicoChamadas(AtendimentoRepository atendimentos, ConsultorioRepository consultorios,
                           ChamadaRepository chamadas, OrdenadorFila ordenador, RegrasDeChamada regras,
                           Auditoria auditoria, UsuarioAtual usuarioAtual, Relogio relogio,
                           ApplicationEventPublisher eventos, TransactionTemplate transacao) {
        this.atendimentos = atendimentos;
        this.consultorios = consultorios;
        this.chamadas = chamadas;
        this.ordenador = ordenador;
        this.regras = regras;
        this.auditoria = auditoria;
        this.usuarioAtual = usuarioAtual;
        this.relogio = relogio;
        this.eventos = eventos;
        this.transacao = transacao;
    }

    /**
     * Section 11.3: two rooms that read the same first patient at the same time both try to call them. The
     * version of the visit lets only one succeed; the other tries once more, now with the next patient in line.
     */
    @RolesAllowed({"MEDICO", "COORDENADOR"})
    public String chamarProximo(UUID consultorioId) {
        try {
            return emTransacao(() -> chamarPrimeiroDaFila(consultorioId));
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException conflito) {
            return emTransacao(() -> chamarPrimeiroDaFila(consultorioId));
        }
    }

    /** RN09: calling someone out of the queue order needs a reason. */
    @RolesAllowed({"MEDICO", "COORDENADOR"})
    public String chamarEspecifico(UUID consultorioId, UUID atendimentoId, String motivo) {
        try {
            return emTransacao(() -> {
                Atendimento atendimento = buscarAtendimento(atendimentoId);
                boolean eOPrimeiro = primeiroDaFila().map(p -> p.getId().equals(atendimentoId)).orElse(false);
                if (!eOPrimeiro && (motivo == null || motivo.isBlank())) {
                    throw new RegraNegocioException("Informe o motivo para chamar fora da ordem da fila");
                }
                return chamar(atendimento, consultorioLivre(consultorioId), eOPrimeiro ? null : motivo.trim());
            });
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException conflito) {
            throw new RegraNegocioException("Este paciente acabou de ser chamado para outro consultório");
        }
    }

    /** RN10: one more call of the patient who has not come in yet. */
    @RolesAllowed({"MEDICO", "COORDENADOR"})
    public void chamarNovamente(UUID consultorioId) {
        emTransacao(() -> {
            Consultorio consultorio = buscarConsultorio(consultorioId);
            Atendimento atendimento = atendimentoNoConsultorio(consultorio);
            atendimento.chamarNovamente(relogio.agora(), regras);
            registrarChamada(atendimento, consultorio, null);
            return null;
        });
    }

    @RolesAllowed({"MEDICO", "COORDENADOR"})
    public void registrarComparecimento(UUID consultorioId) {
        emTransacao(() -> {
            Atendimento atendimento = atendimentoNoConsultorio(buscarConsultorio(consultorioId));
            atendimento.registrarComparecimento();
            auditoria.registrar(atendimento.getId(), "COMPARECIMENTO", Map.of());
            eventos.publishEvent(new EventoFila.ConsultorioAlterado(consultorioId));
            return null;
        });
    }

    /** RN10: after the last call, the visit counts as walked out and the room is free again. */
    @RolesAllowed({"MEDICO", "COORDENADOR"})
    public void registrarNaoComparecimento(UUID consultorioId) {
        emTransacao(() -> {
            Consultorio consultorio = buscarConsultorio(consultorioId);
            Atendimento atendimento = atendimentoNoConsultorio(consultorio);
            atendimento.registrarNaoComparecimento(relogio.agora(), regras);
            consultorio.liberar();
            auditoria.registrar(atendimento.getId(), "EVASAO", Map.of("tentativas",
                    atendimento.getTentativasDeChamada()));
            eventos.publishEvent(new EventoFila.AtendimentoEncerrado(atendimento.getId()));
            return null;
        });
    }

    /** RF07: discharge, admission or transfer, and the room is free again. */
    @RolesAllowed({"MEDICO", "COORDENADOR"})
    public void encerrar(UUID consultorioId, Desfecho desfecho) {
        if (desfecho == null || desfecho == Desfecho.EVASAO) {
            throw new RegraNegocioException("Escolha alta, internação ou transferência");
        }
        emTransacao(() -> {
            Consultorio consultorio = buscarConsultorio(consultorioId);
            Atendimento atendimento = atendimentoNoConsultorio(consultorio);
            atendimento.encerrar(desfecho, relogio.agora());
            consultorio.liberar();
            auditoria.registrar(atendimento.getId(), "ENCERRAMENTO", Map.of("desfecho", desfecho.name()));
            eventos.publishEvent(new EventoFila.AtendimentoEncerrado(atendimento.getId()));
            return null;
        });
    }

    private String chamarPrimeiroDaFila(UUID consultorioId) {
        Consultorio consultorio = consultorioLivre(consultorioId);
        Atendimento primeiro = primeiroDaFila()
                .orElseThrow(() -> new RegraNegocioException("A fila está vazia"));
        return chamar(primeiro, consultorio, null);
    }

    private String chamar(Atendimento atendimento, Consultorio consultorio, String motivoForaDaOrdem) {
        atendimento.chamar(consultorio, relogio.agora());
        registrarChamada(atendimento, consultorio, motivoForaDaOrdem);
        return atendimento.getSenha();
    }

    private void registrarChamada(Atendimento atendimento, Consultorio consultorio, String motivoForaDaOrdem) {
        chamadas.save(new Chamada(atendimento.getId(), consultorio.getId(), atendimento.getTentativasDeChamada(),
                motivoForaDaOrdem, usuarioAtual.atual().nome(), relogio.agora()));
        Map<String, Object> detalhe = new HashMap<>();
        detalhe.put("consultorio", consultorio.getNome());
        detalhe.put("tentativa", atendimento.getTentativasDeChamada());
        if (motivoForaDaOrdem != null) {
            detalhe.put("motivoForaDaOrdem", motivoForaDaOrdem);
        }
        auditoria.registrar(atendimento.getId(), "CHAMADA", detalhe);
        eventos.publishEvent(new EventoFila.PacienteChamado(atendimento.getId(), consultorio.getId(),
                atendimento.getTentativasDeChamada()));
    }

    private Optional<Atendimento> primeiroDaFila() {
        List<Atendimento> fila = ordenador.ordenar(
                atendimentos.comPacientePorStatus(List.of(StatusAtendimento.AGUARDANDO)));
        return fila.stream().findFirst();
    }

    private Consultorio consultorioLivre(UUID consultorioId) {
        Consultorio consultorio = buscarConsultorio(consultorioId);
        if (consultorio.getEstado() != EstadoConsultorio.LIVRE) {
            throw new RegraNegocioException(consultorio.getNome() + " não está livre");
        }
        return consultorio;
    }

    private Atendimento atendimentoNoConsultorio(Consultorio consultorio) {
        if (consultorio.getAtendimentoAtual() == null) {
            throw new RegraNegocioException(consultorio.getNome() + " não tem paciente");
        }
        return buscarAtendimento(consultorio.getAtendimentoAtual());
    }

    private Consultorio buscarConsultorio(UUID consultorioId) {
        return consultorios.findById(consultorioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consultório não encontrado"));
    }

    private Atendimento buscarAtendimento(UUID atendimentoId) {
        return atendimentos.findById(atendimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atendimento não encontrado"));
    }

    private <T> T emTransacao(Supplier<T> acao) {
        return transacao.execute(status -> acao.get());
    }
}
