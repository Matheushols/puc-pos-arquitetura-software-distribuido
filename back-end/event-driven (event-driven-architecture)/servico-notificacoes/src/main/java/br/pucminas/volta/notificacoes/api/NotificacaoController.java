package br.pucminas.volta.notificacoes.api;

import br.pucminas.volta.notificacoes.dominio.Notificacao;
import br.pucminas.volta.notificacoes.persistencia.NotificacaoRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The user's notifications, newest first, with when each was or will be sent. */
@RestController
public class NotificacaoController {

    private final NotificacaoRepository notificacoes;

    public NotificacaoController(NotificacaoRepository notificacoes) {
        this.notificacoes = notificacoes;
    }

    public record NotificacaoDoUsuario(UUID id, String tipo, String mensagem, boolean urgente, Instant criadaEm,
                                       Instant agendadaPara, Instant enviadaEm) {

        static NotificacaoDoUsuario de(Notificacao n) {
            return new NotificacaoDoUsuario(n.id(), n.tipo(), n.mensagem(), n.urgente(), n.criadaEm(),
                    n.agendadaPara(), n.enviadaEm());
        }
    }

    @GetMapping("/api/v1/usuarios/{usuarioId}/notificacoes")
    @Transactional(readOnly = true)
    public List<NotificacaoDoUsuario> listar(@PathVariable UUID usuarioId) {
        return notificacoes.findByUsuarioIdOrderByCriadaEmDesc(usuarioId).stream().map(NotificacaoDoUsuario::de).toList();
    }
}
