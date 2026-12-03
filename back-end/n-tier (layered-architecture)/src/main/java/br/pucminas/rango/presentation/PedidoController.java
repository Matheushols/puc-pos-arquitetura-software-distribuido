package br.pucminas.rango.presentation;

import br.pucminas.rango.business.AvaliacaoService;
import br.pucminas.rango.business.PedidoService;
import br.pucminas.rango.business.regras.AcaoPedido;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.presentation.dto.AvaliacaoRequest;
import br.pucminas.rango.presentation.dto.AvaliacaoResponse;
import br.pucminas.rango.presentation.dto.CancelamentoRequest;
import br.pucminas.rango.presentation.dto.CotacaoResponse;
import br.pucminas.rango.presentation.dto.CriarPedidoRequest;
import br.pucminas.rango.presentation.dto.PedidoResponse;
import br.pucminas.rango.presentation.mapper.PedidoMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** One endpoint per life-cycle action instead of a generic status PATCH (section 11). */
@RestController
@RequestMapping(Api.V1 + "/pedidos")
public class PedidoController {

    private final PedidoService pedidos;
    private final AvaliacaoService avaliacoes;

    public PedidoController(PedidoService pedidos, AvaliacaoService avaliacoes) {
        this.pedidos = pedidos;
        this.avaliacoes = avaliacoes;
    }

    @PostMapping("/cotacao")
    public CotacaoResponse cotar(@Valid @RequestBody CriarPedidoRequest request) {
        return PedidoMapper.paraResponse(pedidos.cotar(PedidoMapper.paraComando(request)));
    }

    @PostMapping
    public ResponseEntity<PedidoResponse> criar(@Valid @RequestBody CriarPedidoRequest request) {
        Pedido pedido = pedidos.criar(PedidoMapper.paraComando(request));
        var local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(pedido.getId());
        return ResponseEntity.created(local.toUri()).body(PedidoMapper.paraResponse(pedido));
    }

    @GetMapping("/{id}")
    public PedidoResponse buscar(@PathVariable Long id) {
        return PedidoMapper.paraResponse(pedidos.buscar(id));
    }

    @PostMapping("/{id}/confirmar")
    public PedidoResponse confirmar(@PathVariable Long id) {
        return avancar(id, AcaoPedido.CONFIRMAR);
    }

    @PostMapping("/{id}/iniciar-preparo")
    public PedidoResponse iniciarPreparo(@PathVariable Long id) {
        return avancar(id, AcaoPedido.INICIAR_PREPARO);
    }

    @PostMapping("/{id}/despachar")
    public PedidoResponse despachar(@PathVariable Long id) {
        return avancar(id, AcaoPedido.DESPACHAR);
    }

    @PostMapping("/{id}/entregar")
    public PedidoResponse entregar(@PathVariable Long id) {
        return avancar(id, AcaoPedido.ENTREGAR);
    }

    @PostMapping("/{id}/cancelar")
    public PedidoResponse cancelar(@PathVariable Long id, @Valid @RequestBody CancelamentoRequest request) {
        return PedidoMapper.paraResponse(pedidos.cancelar(id, request.motivo()));
    }

    @PostMapping("/{id}/recusar")
    public PedidoResponse recusar(@PathVariable Long id, @Valid @RequestBody CancelamentoRequest request) {
        return PedidoMapper.paraResponse(pedidos.recusar(id, request.motivo()));
    }

    @PostMapping("/{id}/avaliacao")
    @ResponseStatus(HttpStatus.CREATED)
    public AvaliacaoResponse avaliar(@PathVariable Long id, @Valid @RequestBody AvaliacaoRequest request) {
        return PedidoMapper.paraResponse(avaliacoes.avaliar(id, request.nota(), request.comentario()));
    }

    private PedidoResponse avancar(Long id, AcaoPedido acao) {
        return PedidoMapper.paraResponse(pedidos.avancar(id, acao));
    }
}
