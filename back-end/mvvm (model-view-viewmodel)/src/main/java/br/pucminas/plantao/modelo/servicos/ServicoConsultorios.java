package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.entidades.Consultorio;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.plantao.modelo.repositorios.ConsultorioRepository;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** RF08 and RN11: the coordinator opens, closes and moves rooms. */
@Service
@Transactional
@RolesAllowed("COORDENADOR")
public class ServicoConsultorios {

    private final ConsultorioRepository consultorios;
    private final Auditoria auditoria;
    private final ApplicationEventPublisher eventos;

    public ServicoConsultorios(ConsultorioRepository consultorios, Auditoria auditoria,
                               ApplicationEventPublisher eventos) {
        this.consultorios = consultorios;
        this.auditoria = auditoria;
        this.eventos = eventos;
    }

    public void abrir(UUID consultorioId) {
        alterar(consultorioId, "ABERTURA_CONSULTORIO", Consultorio::abrir);
    }

    public void fechar(UUID consultorioId) {
        alterar(consultorioId, "FECHAMENTO_CONSULTORIO", Consultorio::fechar);
    }

    /** RN11: the doctor went to the emergency room. */
    public void deslocar(UUID consultorioId) {
        alterar(consultorioId, "DESLOCAMENTO_MEDICO", Consultorio::deslocar);
    }

    public void retornar(UUID consultorioId) {
        alterar(consultorioId, "RETORNO_MEDICO", Consultorio::retornar);
    }

    private void alterar(UUID consultorioId, String acao, Consumer<Consultorio> mudanca) {
        Consultorio consultorio = consultorios.findById(consultorioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consultório não encontrado"));
        mudanca.accept(consultorio);
        auditoria.registrar(null, acao, Map.of("consultorio", consultorio.getNome()));
        eventos.publishEvent(new EventoFila.ConsultorioAlterado(consultorioId));
    }
}
