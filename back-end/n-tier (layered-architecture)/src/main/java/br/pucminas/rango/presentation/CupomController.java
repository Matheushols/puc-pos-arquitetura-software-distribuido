package br.pucminas.rango.presentation;

import br.pucminas.rango.business.CupomService;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.presentation.dto.CupomRequest;
import br.pucminas.rango.presentation.dto.CupomResponse;
import br.pucminas.rango.presentation.mapper.CupomMapper;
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
@RequestMapping(Api.V1 + "/cupons")
public class CupomController {

    private final CupomService cupons;

    public CupomController(CupomService cupons) {
        this.cupons = cupons;
    }

    @PostMapping
    public ResponseEntity<CupomResponse> cadastrar(@Valid @RequestBody CupomRequest request) {
        Cupom cupom = cupons.cadastrar(CupomMapper.paraComando(request));
        var local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{codigo}").buildAndExpand(cupom.getCodigo());
        return ResponseEntity.created(local.toUri()).body(CupomMapper.paraResponse(cupom));
    }

    @GetMapping("/{codigo}")
    public CupomResponse buscar(@PathVariable String codigo) {
        return CupomMapper.paraResponse(cupons.buscarPorCodigo(codigo));
    }
}
