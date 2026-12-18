package br.pucminas.rotaviva.painel.web;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.AlertasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.FiltroAlertas;
import br.pucminas.rotaviva.monitoramento.v1.NovoAlerta;
import br.pucminas.rotaviva.monitoramento.v1.Reconhecimento;
import br.pucminas.rotaviva.monitoramento.v1.Severidade;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import br.pucminas.rotaviva.painel.grpc.Chamadas;
import br.pucminas.rotaviva.painel.grpc.Escuta;
import br.pucminas.rotaviva.painel.grpc.Json;
import io.grpc.ManagedChannel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/alertas")
@Tag(name = "Alertas", description = "rotaviva.monitoramento.v1.Alertas (servico de monitoramento)")
class AlertasController {

    @Schema(name = "NovoAlerta")
    record NovoAlertaPedido(
            @Schema(example = "1042") int veiculoId,
            @Schema(example = "ORDEM_SEM_CONFIRMACAO") TipoAlerta tipo,
            @Schema(example = "ATENCAO") Severidade severidade,
            @Schema(example = "teste pela borda") String descricao) {
    }

    private final Chamadas chamadas;
    private final AlertasGrpc.AlertasBlockingStub bloqueante;
    private final AlertasGrpc.AlertasStub assincrono;

    AlertasController(Chamadas chamadas, ManagedChannel canalDaBorda) {
        this.chamadas = chamadas;
        this.bloqueante = AlertasGrpc.newBlockingStub(canalDaBorda);
        this.assincrono = AlertasGrpc.newStub(canalDaBorda);
    }

    @GetMapping("/acompanhamento")
    @Operation(summary = "AcompanharAlertas (fluxo)",
            description = "Escuta os alertas ao vivo; com incluirAbertos, comeca pelos que ainda estao abertos.")
    Escuta acompanharAlertas(
            @Parameter(description = "0 = todos os veiculos") @RequestParam(defaultValue = "0") int veiculoId,
            @RequestParam(defaultValue = "true") boolean incluirAbertos,
            @Parameter(description = "segundos de escuta (1 a 60)") @RequestParam(defaultValue = "5") int segundos,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var filtro = FiltroAlertas.newBuilder().setVeiculoId(veiculoId).setIncluirAbertos(incluirAbertos).build();
        return chamadas.<AlertasGrpc.AlertasStub, Alerta>escutar(assincrono, autorizacao, segundos,
                (stub, observador) -> stub.acompanharAlertas(filtro, observador));
    }

    @PostMapping("/{alertaId}/reconhecimento")
    @Operation(summary = "ReconhecerAlerta", description = "O operador assume o alerta (OPERADOR).")
    JsonNode reconhecerAlerta(
            @PathVariable String alertaId,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = Reconhecimento.newBuilder().setAlertaId(alertaId).build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).reconhecerAlerta(pedido));
    }

    @PostMapping
    @Operation(summary = "RegistrarAlerta (interno)",
            description = "Metodo interno da Central: a borda responde 403 a quem vem de fora.")
    JsonNode registrarAlerta(
            @RequestBody NovoAlertaPedido corpo,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = NovoAlerta.newBuilder()
                .setVeiculoId(corpo.veiculoId())
                .setTipo(corpo.tipo())
                .setSeveridade(corpo.severidade())
                .setDescricao(corpo.descricao() == null ? "" : corpo.descricao())
                .build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).registrarAlerta(pedido));
    }
}
