package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.OrdemRegrasRequest;
import br.pucminas.lastro.api.dto.RegraRequest;
import br.pucminas.lastro.api.dto.RegraResponse;
import br.pucminas.lastro.api.mapper.CadastroMapper;
import br.pucminas.lastro.aplicacao.CadastroService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** RF05 */
@RestController
@RequestMapping(Api.V1 + "/regras")
public class RegraController {

    private final CadastroService cadastros;

    public RegraController(CadastroService cadastros) {
        this.cadastros = cadastros;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegraResponse cadastrar(@Valid @RequestBody RegraRequest request) {
        return CadastroMapper.paraResponse(cadastros.cadastrarRegra(CadastroMapper.paraComando(request)));
    }

    @GetMapping
    public List<RegraResponse> listar() {
        return cadastros.listarRegras().stream().map(CadastroMapper::paraResponse).toList();
    }

    @PutMapping("/ordem")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reordenar(@Valid @RequestBody OrdemRegrasRequest request) {
        cadastros.reordenarRegras(request.ids());
    }
}
