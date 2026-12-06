package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.TituloRequest;
import br.pucminas.lastro.api.dto.TituloResponse;
import br.pucminas.lastro.api.mapper.CadastroMapper;
import br.pucminas.lastro.aplicacao.CadastroService;
import br.pucminas.lastro.dominio.StatusTitulo;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping(Api.V1 + "/titulos")
public class TituloController {

    private final CadastroService cadastros;

    public TituloController(CadastroService cadastros) {
        this.cadastros = cadastros;
    }

    /** RF03 */
    @ApiResponse(responseCode = "201", description = "Título cadastrado em aberto")
    @ApiResponse(responseCode = "400", description = "Dados do título inválidos")
    @ApiResponse(responseCode = "404", description = "Contato não encontrado")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TituloResponse cadastrar(@Valid @RequestBody TituloRequest request) {
        return CadastroMapper.paraResponse(cadastros.cadastrarTitulo(CadastroMapper.paraComando(request)));
    }

    /** RF04 */
    @ApiResponse(responseCode = "200", description = "Títulos que atendem aos filtros")
    @ApiResponse(responseCode = "400", description = "Filtro com valor inválido")
    @GetMapping
    public List<TituloResponse> listar(@RequestParam(required = false) StatusTitulo status,
                                       @RequestParam(required = false) LocalDate venceDe,
                                       @RequestParam(required = false) LocalDate venceAte) {
        return cadastros.listarTitulos(status, venceDe, venceAte).stream().map(CadastroMapper::paraResponse).toList();
    }
}
