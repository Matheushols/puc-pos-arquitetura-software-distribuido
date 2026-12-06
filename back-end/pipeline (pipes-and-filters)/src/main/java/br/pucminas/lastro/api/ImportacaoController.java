package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.ImportacaoAceitaResponse;
import br.pucminas.lastro.api.dto.ImportacaoResponse;
import br.pucminas.lastro.api.dto.ItemQuarentenaResponse;
import br.pucminas.lastro.api.mapper.ImportacaoMapper;
import br.pucminas.lastro.aplicacao.ImportacaoService;
import br.pucminas.lastro.dominio.Importacao;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
    @ApiResponse(responseCode = "202", description = "Extrato recebido; o pipeline roda em segundo plano (consulte o Location)")
    @ApiResponse(responseCode = "400", description = "Faltou o campo arquivo")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada")
    @ApiResponse(responseCode = "409", description = "Este arquivo já foi importado nesta conta")
    @ApiResponse(responseCode = "413", description = "Arquivo acima de 5 MB ou com mais de 20.000 lançamentos")
    @ApiResponse(responseCode = "415", description = "Não é OFX e a conta não tem layout de CSV")
    @ApiResponse(responseCode = "422", description = "Extrato de outra conta ou com conteúdo inválido")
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
    @ApiResponse(responseCode = "200", description = "Situação da importação, com resumo e métricas por filtro (também quando FALHOU)")
    @ApiResponse(responseCode = "404", description = "Importação não encontrada")
    @GetMapping(Api.V1 + "/importacoes/{id}")
    public ImportacaoResponse consultar(@PathVariable long id) {
        return ImportacaoMapper.paraResponse(importacoes.detalhar(id));
    }

    /** RF08 */
    @ApiResponse(responseCode = "200", description = "Itens recusados, com a linha original e o motivo")
    @ApiResponse(responseCode = "404", description = "Importação não encontrada")
    @GetMapping(Api.V1 + "/importacoes/{id}/quarentena")
    public List<ItemQuarentenaResponse> quarentena(@PathVariable long id) {
        return importacoes.quarentena(id).stream().map(ImportacaoMapper::paraResponse).toList();
    }
}
