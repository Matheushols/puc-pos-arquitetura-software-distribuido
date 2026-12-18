package br.pucminas.rotaviva.painel.web;

import java.time.Duration;
import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.rotaviva.painel.grpc.Chamadas;
import br.pucminas.rotaviva.painel.grpc.Escuta;
import br.pucminas.rotaviva.painel.grpc.Json;
import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.PedidoAcompanhamento;
import br.pucminas.rotaviva.telemetria.v1.PedidoFrota;
import br.pucminas.rotaviva.telemetria.v1.PedidoTrajeto;
import br.pucminas.rotaviva.telemetria.v1.PedidoVeiculo;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.ManagedChannel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api")
@Tag(name = "Telemetria", description = "rotaviva.telemetria.v1.Telemetria (servico de ingestao)")
class TelemetriaController {

    private final Chamadas chamadas;
    private final TelemetriaGrpc.TelemetriaBlockingStub bloqueante;
    private final TelemetriaGrpc.TelemetriaStub assincrono;

    TelemetriaController(Chamadas chamadas, ManagedChannel canalDaBorda) {
        this.chamadas = chamadas;
        this.bloqueante = TelemetriaGrpc.newBlockingStub(canalDaBorda);
        this.assincrono = TelemetriaGrpc.newStub(canalDaBorda);
    }

    @GetMapping("/veiculos/{veiculoId}")
    @Operation(summary = "ConsultarVeiculo", description = "Cadastro do veiculo e a ultima posicao recebida.")
    JsonNode consultarVeiculo(@PathVariable int veiculoId, @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = PedidoVeiculo.newBuilder().setVeiculoId(veiculoId).build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).consultarVeiculo(pedido));
    }

    @GetMapping("/veiculos/{veiculoId}/trajeto")
    @Operation(summary = "ConsultarTrajeto", description = "Posicoes do veiculo no intervalo (padrao: a ultima hora).")
    JsonNode consultarTrajeto(
            @PathVariable int veiculoId,
            @Parameter(description = "inicio, ISO-8601 (ex.: 2026-12-17T10:00:00Z)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant inicio,
            @Parameter(description = "fim, ISO-8601")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fim,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        Instant ate = fim != null ? fim : Instant.now();
        Instant desde = inicio != null ? inicio : ate.minus(Duration.ofHours(1));
        var pedido = PedidoTrajeto.newBuilder()
                .setVeiculoId(veiculoId)
                .setInicioMs(desde.toEpochMilli())
                .setFimMs(ate.toEpochMilli())
                .build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).consultarTrajeto(pedido));
    }

    @GetMapping("/veiculos/{veiculoId}/acompanhamento")
    @Operation(summary = "AcompanharVeiculo (fluxo)", description = "Escuta as posicoes do veiculo ao vivo pelo tempo pedido.")
    Escuta acompanharVeiculo(
            @PathVariable int veiculoId,
            @Parameter(description = "segundos de escuta (1 a 60)") @RequestParam(defaultValue = "15") int segundos,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = PedidoAcompanhamento.newBuilder().setVeiculoId(veiculoId).build();
        return chamadas.<TelemetriaGrpc.TelemetriaStub, Posicao>escutar(assincrono, autorizacao, segundos,
                (stub, observador) -> stub.acompanharVeiculo(pedido, observador));
    }

    @GetMapping("/frota/acompanhamento")
    @Operation(summary = "AcompanharFrota (fluxo, interno)",
            description = "Metodo interno do Monitoramento: a borda responde 403 a quem vem de fora (T21).")
    Escuta acompanharFrota(
            @RequestParam(defaultValue = "5") int segundos,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = PedidoFrota.newBuilder().setDesdeMs(Instant.now().minusSeconds(60).toEpochMilli()).build();
        return chamadas.<TelemetriaGrpc.TelemetriaStub, Posicao>escutar(assincrono, autorizacao, segundos,
                (stub, observador) -> stub.acompanharFrota(pedido, observador));
    }
}
