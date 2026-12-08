package br.pucminas.volta.notificacoes.envio;

import br.pucminas.volta.notificacoes.aplicacao.CanalDeEnvio;
import br.pucminas.volta.notificacoes.dominio.Notificacao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** The MVP channel: writes to the log what a push provider would deliver. */
@Component
class CanalDeLog implements CanalDeEnvio {

    private static final Logger LOG = LoggerFactory.getLogger(CanalDeLog.class);

    @Override
    public void enviar(Notificacao notificacao) {
        LOG.info("Notificação para {}: {}", notificacao.usuarioId(), notificacao.mensagem());
    }
}
