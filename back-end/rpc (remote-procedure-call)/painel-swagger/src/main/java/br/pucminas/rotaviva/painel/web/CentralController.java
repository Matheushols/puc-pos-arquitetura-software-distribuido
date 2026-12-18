package br.pucminas.rotaviva.painel.web;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.rotaviva.central.v1.EventoConversa;
import br.pucminas.rotaviva.central.v1.CentralGrpc;
import br.pucminas.rotaviva.central.v1.FiltroConversas;
import br.pucminas.rotaviva.central.v1.NovaOrdem;
import br.pucminas.rotaviva.central.v1.NovoTexto;
import br.pucminas.rotaviva.central.v1.TipoOrdem;
import br.pucminas.rotaviva.painel.grpc.Chamadas;
import br.pucminas.rotaviva.painel.grpc.Escuta;
import br.pucminas.rotaviva.painel.grpc.Json;
import io.grpc.ManagedChannel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api")
@Tag(name = "Central", description = "rotaviva.central.v1.Central (servico central)")
class CentralController {

    @Schema(name = "NovaOrdem")
    record NovaOrdemPedido(
            @Schema(example = "42") long motoristaId,
            @Schema(example = "PARAR_PARA_PAUSA") TipoOrdem tipo,
            @Schema(example = "Pare no posto do km 380 para a pausa obrigatoria") String instrucao) {
    }

    @Schema(name = "NovoTexto")
    record NovoTextoPedido(
            @Schema(example = "42") long motoristaId,
            @Schema(example = "Como esta a pista na serra?") String texto) {
    }

    private final Chamadas chamadas;
    private final CentralGrpc.CentralBlockingStub bloqueante;
    private final CentralGrpc.CentralStub assincrono;

    CentralController(Chamadas chamadas, ManagedChannel canalDaBorda) {
        this.chamadas = chamadas;
        this.bloqueante = CentralGrpc.newBlockingStub(canalDaBorda);
        this.assincrono = CentralGrpc.newStub(canalDaBorda);
    }

    @PostMapping("/ordens")
    @Operation(summary = "EnviarOrdem", description = "Ordem ao motorista; o app confirma pelo Canal (OPERADOR).")
    JsonNode enviarOrdem(
            @RequestBody NovaOrdemPedido corpo,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = NovaOrdem.newBuilder()
                .setMotoristaId(corpo.motoristaId())
                .setTipo(corpo.tipo() == null ? TipoOrdem.TIPO_ORDEM_NAO_INFORMADO : corpo.tipo())
                .setInstrucao(corpo.instrucao() == null ? "" : corpo.instrucao())
                .build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).enviarOrdem(pedido));
    }

    @PostMapping("/textos")
    @Operation(summary = "EnviarTexto", description = "Texto livre ao motorista com o canal aberto (OPERADOR).")
    JsonNode enviarTexto(
            @RequestBody NovoTextoPedido corpo,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = NovoTexto.newBuilder()
                .setMotoristaId(corpo.motoristaId())
                .setTexto(corpo.texto() == null ? "" : corpo.texto())
                .build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).enviarTexto(pedido));
    }

    @GetMapping("/conversas/acompanhamento")
    @Operation(summary = "AcompanharConversas (fluxo)",
            description = "Escuta o que os motoristas mandam pelo Canal (OPERADOR ou GESTOR).")
    Escuta acompanharConversas(
            @Parameter(description = "0 = todos os motoristas") @RequestParam(defaultValue = "0") long motoristaId,
            @Parameter(description = "segundos de escuta (1 a 60)") @RequestParam(defaultValue = "10") int segundos,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var filtro = FiltroConversas.newBuilder().setMotoristaId(motoristaId).build();
        return chamadas.<CentralGrpc.CentralStub, EventoConversa>escutar(assincrono, autorizacao, segundos,
                (stub, observador) -> stub.acompanharConversas(filtro, observador));
    }
}
