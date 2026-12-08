package br.pucminas.volta.notificacoes.aplicacao;

import br.pucminas.volta.notificacoes.dominio.Notificacao;
import br.pucminas.volta.notificacoes.persistencia.NotificacaoRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Sends what is due, in small transactions, oldest first. */
@Service
public class EnvioDeNotificacoes {

    private static final int LOTE = 100;

    private final NotificacaoRepository notificacoes;
    private final CanalDeEnvio canal;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public EnvioDeNotificacoes(NotificacaoRepository notificacoes, CanalDeEnvio canal, TransactionTemplate transacao,
                               Clock relogio) {
        this.notificacoes = notificacoes;
        this.canal = canal;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${volta.notificacoes.intervalo-envio-ms:1000}")
    public void enviarProntas() {
        Integer enviadas;
        do {
            enviadas = transacao.execute(status -> enviarLote());
        } while (enviadas != null && enviadas == LOTE);
    }

    private int enviarLote() {
        Instant agora = relogio.instant();
        List<Notificacao> prontas = notificacoes.travarProntas(agora, LOTE);
        for (Notificacao notificacao : prontas) {
            canal.enviar(notificacao);
            notificacao.enviada(agora);
        }
        return prontas.size();
    }
}
