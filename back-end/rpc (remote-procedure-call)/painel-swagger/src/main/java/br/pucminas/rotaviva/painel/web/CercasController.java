package br.pucminas.rotaviva.painel.web;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.rotaviva.monitoramento.v1.Area;
import br.pucminas.rotaviva.monitoramento.v1.CercasGrpc;
import br.pucminas.rotaviva.monitoramento.v1.Coordenada;
import br.pucminas.rotaviva.monitoramento.v1.Corredor;
import br.pucminas.rotaviva.monitoramento.v1.NovaCerca;
import br.pucminas.rotaviva.monitoramento.v1.PedidoListagem;
import br.pucminas.rotaviva.monitoramento.v1.PedidoRemocao;
import br.pucminas.rotaviva.monitoramento.v1.TipoArea;
import br.pucminas.rotaviva.painel.grpc.Chamadas;
import br.pucminas.rotaviva.painel.grpc.Json;
import io.grpc.ManagedChannel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/cercas")
@Tag(name = "Cercas", description = "rotaviva.monitoramento.v1.Cercas (servico de monitoramento)")
class CercasController {

    @Schema(description = "coordenada em graus decimais; vai ao gRPC em micrograus (x 1.000.000)")
    record Ponto(@Schema(example = "-19.9") double latitude, @Schema(example = "-43.9") double longitude) {

        Coordenada emMicrograus() {
            return Coordenada.newBuilder()
                    .setLatitudeE6((int) Math.round(latitude * 1_000_000))
                    .setLongitudeE6((int) Math.round(longitude * 1_000_000))
                    .build();
        }
    }

    record CorredorPedido(int veiculoId, List<Ponto> trajeto, @Schema(example = "500") int metadeLarguraM) {
    }

    record AreaPedido(@Schema(example = "RISCO") TipoArea tipo, List<Ponto> vertices) {
    }

    @Schema(name = "NovaCerca", description = "informe corredor ou area, nao os dois", example = """
            {"nome": "Area de risco de teste", "area": {"tipo": "RISCO", "vertices": [
              {"latitude": -19.95, "longitude": -43.95}, {"latitude": -19.95, "longitude": -43.90},
              {"latitude": -19.90, "longitude": -43.90}, {"latitude": -19.90, "longitude": -43.95}]}}""")
    record NovaCercaPedido(String nome, CorredorPedido corredor, AreaPedido area) {
    }

    private final Chamadas chamadas;
    private final CercasGrpc.CercasBlockingStub bloqueante;

    CercasController(Chamadas chamadas, ManagedChannel canalDaBorda) {
        this.chamadas = chamadas;
        this.bloqueante = CercasGrpc.newBlockingStub(canalDaBorda);
    }

    @PostMapping
    @Operation(summary = "CriarCerca", description = "Corredor de um veiculo ou area de risco/base (GESTOR ou OPERADOR).")
    JsonNode criarCerca(
            @RequestBody NovaCercaPedido corpo,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = NovaCerca.newBuilder().setNome(corpo.nome() == null ? "" : corpo.nome());
        if (corpo.corredor() != null) {
            pedido.setCorredor(Corredor.newBuilder()
                    .setVeiculoId(corpo.corredor().veiculoId())
                    .addAllTrajeto(emMicrograus(corpo.corredor().trajeto()))
                    .setMetadeLarguraM(corpo.corredor().metadeLarguraM()));
        } else if (corpo.area() != null) {
            pedido.setArea(Area.newBuilder()
                    .setTipo(corpo.area().tipo() == null ? TipoArea.TIPO_AREA_NAO_INFORMADO : corpo.area().tipo())
                    .addAllVertices(emMicrograus(corpo.area().vertices())));
        }
        return Json.de(chamadas.unaria(bloqueante, autorizacao).criarCerca(pedido.build()));
    }

    @GetMapping
    @Operation(summary = "ListarCercas", description = "Cercas ativas; com veiculoId, so as que valem para ele.")
    JsonNode listarCercas(
            @Parameter(description = "0 = todas") @RequestParam(defaultValue = "0") int veiculoId,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = PedidoListagem.newBuilder().setVeiculoId(veiculoId).build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).listarCercas(pedido));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "RemoverCerca", description = "Desativa a cerca (GESTOR ou OPERADOR).")
    JsonNode removerCerca(
            @PathVariable String id,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao) {
        var pedido = PedidoRemocao.newBuilder().setId(id).build();
        return Json.de(chamadas.unaria(bloqueante, autorizacao).removerCerca(pedido));
    }

    private static List<Coordenada> emMicrograus(List<Ponto> pontos) {
        return pontos == null ? List.of() : pontos.stream().map(Ponto::emMicrograus).toList();
    }
}
