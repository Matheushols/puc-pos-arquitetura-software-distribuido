package br.pucminas.aval.orquestrador.atividades;

import br.pucminas.aval.api.infra.Notificacao;
import br.pucminas.aval.api.infra.RegistroAuditoria;
import io.temporal.activity.ActivityInterface;

@ActivityInterface
public interface InfraAtividades {

    void notificar(Notificacao notificacao, String chaveIdempotencia);

    void auditar(RegistroAuditoria registro, String chaveIdempotencia);
}
