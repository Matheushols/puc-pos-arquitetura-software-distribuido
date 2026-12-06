package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.ContatoRequest;
import br.pucminas.lastro.api.dto.ContatoResponse;
import br.pucminas.lastro.api.mapper.CadastroMapper;
import br.pucminas.lastro.aplicacao.CadastroService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(Api.V1 + "/contatos")
public class ContatoController {

    private final CadastroService cadastros;

    public ContatoController(CadastroService cadastros) {
        this.cadastros = cadastros;
    }

    /** RF02 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContatoResponse cadastrar(@Valid @RequestBody ContatoRequest request) {
        return CadastroMapper.paraResponse(cadastros.cadastrarContato(CadastroMapper.paraComando(request)));
    }
}
