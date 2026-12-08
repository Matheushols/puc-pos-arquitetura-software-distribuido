package br.pucminas.volta.notificacoes.aplicacao;

import br.pucminas.volta.notificacoes.dominio.Notificacao;

/** Push or e-mail. Out of scope in the MVP (section 4): only the adapter changes when a real provider arrives. */
public interface CanalDeEnvio {

    void enviar(Notificacao notificacao);
}
