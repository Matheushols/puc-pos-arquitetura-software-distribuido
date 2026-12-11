package br.pucminas.aval.orquestrador.atividades.http;

import br.pucminas.aval.api.Cabecalhos;
import br.pucminas.aval.api.contratos.Ativacao;
import br.pucminas.aval.api.contratos.ContratoGerado;
import br.pucminas.aval.api.contratos.EnvelopeEnviado;
import br.pucminas.aval.api.contratos.NovoContrato;
import br.pucminas.aval.orquestrador.atividades.ContratosAtividades;
import org.springframework.web.client.RestClient;

import java.util.UUID;

public class ContratosAtividadesHttp implements ContratosAtividades {

    private final RestClient http;

    public ContratosAtividadesHttp(RestClient http) {
        this.http = http;
    }

    @Override
    public ContratoGerado gerarContrato(NovoContrato contrato) {
        return Chamadas.executar("Geração do contrato", () -> http.post().uri("/interno/v1/contratos")
                .header(Cabecalhos.IDEMPOTENCIA, contrato.pedidoId() + ":contrato")
                .body(contrato).retrieve().body(ContratoGerado.class));
    }

    @Override
    public EnvelopeEnviado enviarParaAssinatura(UUID pedidoId) {
        return Chamadas.executar("Envio para assinatura", () -> http.post()
                .uri("/interno/v1/contratos/{pedido}/envelope", pedidoId)
                .header(Cabecalhos.IDEMPOTENCIA, pedidoId + ":envelope")
                .retrieve().body(EnvelopeEnviado.class));
    }

    @Override
    public void cancelarEnvelope(UUID pedidoId) {
        Chamadas.executar("Cancelamento do envelope", () -> http.post()
                .uri("/interno/v1/contratos/{pedido}/envelope/cancelamento", pedidoId)
                .header(Cabecalhos.IDEMPOTENCIA, pedidoId + ":envelope:cancelamento")
                .retrieve().toBodilessEntity());
    }

    @Override
    public void cancelarContrato(UUID pedidoId) {
        Chamadas.executar("Cancelamento do contrato", () -> http.post()
                .uri("/interno/v1/contratos/{pedido}/cancelamento", pedidoId)
                .header(Cabecalhos.IDEMPOTENCIA, pedidoId + ":contrato:cancelamento")
                .retrieve().toBodilessEntity());
    }

    @Override
    public ContratoGerado ativarComCronograma(UUID pedidoId, Ativacao ativacao) {
        return Chamadas.executar("Ativação do contrato", () -> http.post()
                .uri("/interno/v1/contratos/{pedido}/ativacao", pedidoId)
                .header(Cabecalhos.IDEMPOTENCIA, pedidoId + ":contrato:ativacao")
                .body(ativacao).retrieve().body(ContratoGerado.class));
    }
}
