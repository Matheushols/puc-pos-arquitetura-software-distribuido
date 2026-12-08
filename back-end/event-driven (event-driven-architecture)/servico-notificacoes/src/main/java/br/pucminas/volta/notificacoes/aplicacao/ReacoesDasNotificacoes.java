package br.pucminas.volta.notificacoes.aplicacao;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.notificacoes.dominio.HorarioDeSilencio;
import br.pucminas.volta.notificacoes.dominio.Mensagem;
import br.pucminas.volta.notificacoes.dominio.Notificacao;
import br.pucminas.volta.notificacoes.dominio.Redacao;
import br.pucminas.volta.notificacoes.persistencia.NotificacaoRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Creates the notifications of an event. They are sent later by {@link EnvioDeNotificacoes}: a slow channel never
 * holds the partition, and the quiet hours are just a later {@code agendada_para}.
 */
@Service
public class ReacoesDasNotificacoes {

    private final NotificacaoRepository notificacoes;
    private final Clock relogio;
    private final HorarioDeSilencio silencio;

    public ReacoesDasNotificacoes(NotificacaoRepository notificacoes, Clock relogio,
                                  NotificacoesProperties propriedades) {
        this.notificacoes = notificacoes;
        this.relogio = relogio;
        this.silencio = new HorarioDeSilencio(propriedades.fuso(), propriedades.inicioSilencio(),
                propriedades.fimSilencio());
    }

    public void notificar(Envelope<? extends Evento> evento) {
        Instant agora = relogio.instant();
        for (Mensagem mensagem : Redacao.mensagens(evento.dados())) {
            // RN16, also for an event that reaches here twice through different paths (DLQ resend, replay).
            if (!notificacoes.existsByEventoIdAndUsuarioId(evento.eventoId(), mensagem.usuarioId())) {
                notificacoes.save(new Notificacao(evento.eventoId(), mensagem, agora,
                        silencio.agendarPara(agora, mensagem.urgente())));
            }
        }
    }
}
