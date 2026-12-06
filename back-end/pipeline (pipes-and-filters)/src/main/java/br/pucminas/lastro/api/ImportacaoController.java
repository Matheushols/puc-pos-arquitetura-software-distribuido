package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.ImportacaoAceitaResponse;
import br.pucminas.lastro.api.dto.ImportacaoResponse;
import br.pucminas.lastro.api.dto.ItemQuarentenaResponse;
import br.pucminas.lastro.api.mapper.ImportacaoMapper;
import br.pucminas.lastro.aplicacao.ImportacaoService;
import br.pucminas.lastro.dominio.Importacao;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.util.List;

@RestController
public class ImportacaoController {

    private final ImportacaoService importacoes;

    public ImportacaoController(ImportacaoService importacoes) {
        this.importacoes = importacoes;
    }

    /** RF06: 202 Accepted with the Location to poll; the pipeline runs in the background. */
    @PostMapping(path = Api.V1 + "/contas/{contaId}/importacoes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportacaoAceitaResponse> importar(@PathVariable long contaId,
                                                             @RequestPart("arquivo") MultipartFile arquivo)
            throws IOException {
        Importacao importacao = importacoes.receber(contaId, arquivo.getOriginalFilename(), arquivo.getBytes());
        var local = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(Api.V1 + "/importacoes/{id}").buildAndExpand(importacao.getId());
        return ResponseEntity.accepted().location(local.toUri()).body(ImportacaoMapper.paraAceita(importacao));
    }

    /** RF07: answers 200 even when the import FALHOU; the status code is about this request. */
    @GetMapping(Api.V1 + "/importacoes/{id}")
    public ImportacaoResponse consultar(@PathVariable long id) {
        return ImportacaoMapper.paraResponse(importacoes.detalhar(id));
    }

    /** RF08 */
    @GetMapping(Api.V1 + "/importacoes/{id}/quarentena")
    public List<ItemQuarentenaResponse> quarentena(@PathVariable long id) {
        return importacoes.quarentena(id).stream().map(ImportacaoMapper::paraResponse).toList();
    }
}
