package br.pucminas.rango.presentation;

import br.pucminas.rango.business.PedidoService;
import br.pucminas.rango.business.RestauranteService;
import br.pucminas.rango.model.CategoriaRestaurante;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.presentation.dto.CardapioResponse;
import br.pucminas.rango.presentation.dto.DisponibilidadeRequest;
import br.pucminas.rango.presentation.dto.ItemCardapioRequest;
import br.pucminas.rango.presentation.dto.ItemCardapioResponse;
import br.pucminas.rango.presentation.dto.PaginaResponse;
import br.pucminas.rango.presentation.dto.PedidoResumoResponse;
import br.pucminas.rango.presentation.dto.RestauranteRequest;
import br.pucminas.rango.presentation.dto.RestauranteResponse;
import br.pucminas.rango.presentation.dto.RestauranteResumoResponse;
import br.pucminas.rango.presentation.mapper.PedidoMapper;
import br.pucminas.rango.presentation.mapper.RestauranteMapper;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping(Api.V1 + "/restaurantes")
public class RestauranteController {

    private final RestauranteService restaurantes;
    private final PedidoService pedidos;

    public RestauranteController(RestauranteService restaurantes, PedidoService pedidos) {
        this.restaurantes = restaurantes;
        this.pedidos = pedidos;
    }

    @PostMapping
    public ResponseEntity<RestauranteResponse> cadastrar(@Valid @RequestBody RestauranteRequest request) {
        Restaurante restaurante = restaurantes.cadastrar(RestauranteMapper.paraComando(request));
        var local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(restaurante.getId());
        return ResponseEntity.created(local.toUri()).body(detalhe(restaurante));
    }

    @GetMapping
    public PaginaResponse<RestauranteResumoResponse> buscarQueEntregam(
            @RequestParam Long enderecoId,
            @RequestParam(required = false) CategoriaRestaurante categoria,
            @RequestParam(defaultValue = "true") boolean apenasAbertos,
            Pageable pagina) {
        return PaginaResponse.de(restaurantes.buscarQueEntregamEm(enderecoId, categoria, apenasAbertos, pagina),
                RestauranteMapper::paraResumo);
    }

    @GetMapping("/{id}")
    public RestauranteResponse buscar(@PathVariable Long id) {
        return detalhe(restaurantes.buscar(id));
    }

    @PostMapping("/{id}/pausa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pausar(@PathVariable Long id) {
        restaurantes.pausar(id);
    }

    @DeleteMapping("/{id}/pausa")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retomar(@PathVariable Long id) {
        restaurantes.retomar(id);
    }

    @PostMapping("/{id}/itens")
    @ResponseStatus(HttpStatus.CREATED)
    public ItemCardapioResponse cadastrarItem(@PathVariable Long id, @Valid @RequestBody ItemCardapioRequest request) {
        return RestauranteMapper.paraResponse(restaurantes.cadastrarItem(id, RestauranteMapper.paraComando(request)));
    }

    @PutMapping("/{id}/itens/{itemId}/disponibilidade")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void alterarDisponibilidade(@PathVariable Long id, @PathVariable Long itemId,
                                       @Valid @RequestBody DisponibilidadeRequest request) {
        restaurantes.alterarDisponibilidade(id, itemId, request.disponivel());
    }

    @GetMapping("/{id}/cardapio")
    public CardapioResponse cardapio(@PathVariable Long id) {
        return RestauranteMapper.paraCardapio(id, restaurantes.cardapio(id));
    }

    @GetMapping("/{id}/pedidos")
    public PaginaResponse<PedidoResumoResponse> fila(@PathVariable Long id,
                                                     @RequestParam(required = false) StatusPedido status,
                                                     Pageable pagina) {
        return PaginaResponse.de(pedidos.filaDoRestaurante(id, status, pagina), PedidoMapper::paraResumo);
    }

    private RestauranteResponse detalhe(Restaurante restaurante) {
        return RestauranteMapper.paraResponse(restaurante, restaurantes.estaAberto(restaurante));
    }
}
