package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.ContaRequest;
import br.pucminas.lastro.api.dto.ContaResponse;
import br.pucminas.lastro.api.mapper.CadastroMapper;
import br.pucminas.lastro.aplicacao.CadastroService;
import br.pucminas.lastro.dominio.ContaBancaria;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping(Api.V1 + "/contas")
public class ContaController {

    private final CadastroService cadastros;

    public ContaController(CadastroService cadastros) {
        this.cadastros = cadastros;
    }

    /** RF01 */
    @ApiResponse(responseCode = "201", description = "Conta cadastrada")
    @ApiResponse(responseCode = "400", description = "Dados da conta inválidos")
    @PostMapping
    public ResponseEntity<ContaResponse> cadastrar(@Valid @RequestBody ContaRequest request) {
        ContaBancaria conta = cadastros.cadastrarConta(CadastroMapper.paraComando(request));
        var local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(conta.getId());
        return ResponseEntity.created(local.toUri()).body(CadastroMapper.paraResponse(conta));
    }

    @ApiResponse(responseCode = "200", description = "Conta encontrada")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada")
    @GetMapping("/{id}")
    public ContaResponse buscar(@PathVariable long id) {
        return CadastroMapper.paraResponse(cadastros.buscarConta(id));
    }
}
