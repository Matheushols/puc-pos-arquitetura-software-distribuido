package br.pucminas.aval.orquestrador.atividades.http;

import br.pucminas.aval.api.Cabecalhos;
import br.pucminas.aval.api.infra.Notificacao;
import br.pucminas.aval.api.infra.RegistroAuditoria;
import br.pucminas.aval.orquestrador.atividades.InfraAtividades;
import org.springframework.web.client.RestClient;

public class InfraAtividadesHttp implements InfraAtividades {

    private final RestClient http;

    public InfraAtividadesHttp(RestClient http) {
        this.http = http;
    }

    @Override
    public void notificar(Notificacao notificacao, String chaveIdempotencia) {
        Chamadas.executar("Notificação", () -> http.post().uri("/interno/v1/notificacoes")
                .header(Cabecalhos.IDEMPOTENCIA, chaveIdempotencia).body(notificacao).retrieve().toBodilessEntity());
    }

    @Override
    public void auditar(RegistroAuditoria registro, String chaveIdempotencia) {
        Chamadas.executar("Auditoria", () -> http.post().uri("/interno/v1/auditoria")
                .header(Cabecalhos.IDEMPOTENCIA, chaveIdempotencia).body(registro).retrieve().toBodilessEntity());
    }
}
