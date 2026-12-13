package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.entidades.EventoAuditoria;
import br.pucminas.plantao.modelo.relogio.Relogio;
import br.pucminas.plantao.modelo.repositorios.EventoAuditoriaRepository;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/** Section 6.2 and 18: every classification, reclassification, call and closing records who did it and when. */
@Component
public class Auditoria {

    private final EventoAuditoriaRepository eventos;
    private final UsuarioAtual usuarioAtual;
    private final Relogio relogio;

    public Auditoria(EventoAuditoriaRepository eventos, UsuarioAtual usuarioAtual, Relogio relogio) {
        this.eventos = eventos;
        this.usuarioAtual = usuarioAtual;
        this.relogio = relogio;
    }

    public void registrar(UUID atendimentoId, String acao, Map<String, Object> detalhe) {
        eventos.save(new EventoAuditoria(atendimentoId, usuarioAtual.atual().id(), acao, detalhe, relogio.agora()));
    }
}
