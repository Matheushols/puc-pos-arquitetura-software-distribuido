package br.pucminas.aval.clientes.api;

import br.pucminas.aval.api.clientes.ClienteCadastrado;
import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.api.clientes.ResultadoIdentidade;
import br.pucminas.aval.clientes.aplicacao.Cadastro;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Hidden
@RestController
@RequestMapping("/interno/v1/clientes")
public class ClientesInternoController {

    private final Cadastro cadastro;

    public ClientesInternoController(Cadastro cadastro) {
        this.cadastro = cadastro;
    }

    @PostMapping
    public ClienteCadastrado cadastrar(@RequestBody DadosCliente dados) {
        return new ClienteCadastrado(cadastro.cadastrar(dados));
    }

    @PostMapping("/{clienteId}/verificacoes")
    public ResultadoIdentidade verificar(@PathVariable UUID clienteId) {
        return cadastro.verificarIdentidade(clienteId);
    }
}
