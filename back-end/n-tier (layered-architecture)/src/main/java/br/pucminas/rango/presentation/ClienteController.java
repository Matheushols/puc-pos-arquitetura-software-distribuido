package br.pucminas.rango.presentation;

import br.pucminas.rango.business.ClienteService;
import br.pucminas.rango.business.PedidoService;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.presentation.dto.ClienteRequest;
import br.pucminas.rango.presentation.dto.ClienteResponse;
import br.pucminas.rango.presentation.dto.EnderecoRequest;
import br.pucminas.rango.presentation.dto.EnderecoResponse;
import br.pucminas.rango.presentation.dto.PaginaResponse;
import br.pucminas.rango.presentation.dto.PedidoResumoResponse;
import br.pucminas.rango.presentation.mapper.ClienteMapper;
import br.pucminas.rango.presentation.mapper.PedidoMapper;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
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

import java.util.List;

@RestController
@RequestMapping(Api.V1 + "/clientes")
public class ClienteController {

    private final ClienteService clientes;
    private final PedidoService pedidos;

    public ClienteController(ClienteService clientes, PedidoService pedidos) {
        this.clientes = clientes;
        this.pedidos = pedidos;
    }

    @PostMapping
    public ResponseEntity<ClienteResponse> cadastrar(@Valid @RequestBody ClienteRequest request) {
        Cliente cliente = clientes.cadastrar(ClienteMapper.paraComando(request));
        var local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(cliente.getId());
        return ResponseEntity.created(local.toUri()).body(ClienteMapper.paraResponse(cliente));
    }

    @GetMapping("/{id}")
    public ClienteResponse buscar(@PathVariable Long id) {
        return ClienteMapper.paraResponse(clientes.buscar(id));
    }

    @PostMapping("/{id}/enderecos")
    @ResponseStatus(HttpStatus.CREATED)
    public EnderecoResponse cadastrarEndereco(@PathVariable Long id, @Valid @RequestBody EnderecoRequest request) {
        return ClienteMapper.paraResponse(clientes.cadastrarEndereco(id, ClienteMapper.paraComando(request)));
    }

    @GetMapping("/{id}/enderecos")
    public List<EnderecoResponse> listarEnderecos(@PathVariable Long id) {
        return clientes.listarEnderecos(id).stream().map(ClienteMapper::paraResponse).toList();
    }

    @GetMapping("/{id}/pedidos")
    public PaginaResponse<PedidoResumoResponse> listarPedidos(@PathVariable Long id, Pageable pagina) {
        return PaginaResponse.de(pedidos.listarDoCliente(id, pagina), PedidoMapper::paraResumo);
    }
}
