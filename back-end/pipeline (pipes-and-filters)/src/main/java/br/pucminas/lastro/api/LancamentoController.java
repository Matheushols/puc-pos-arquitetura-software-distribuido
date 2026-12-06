package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.ConciliarRequest;
import br.pucminas.lastro.api.dto.LancamentoResponse;
import br.pucminas.lastro.api.dto.LancamentoResumoResponse;
import br.pucminas.lastro.api.dto.RegistrarSemTituloRequest;
import br.pucminas.lastro.api.dto.ResumoMesResponse;
import br.pucminas.lastro.api.mapper.LancamentoMapper;
import br.pucminas.lastro.aplicacao.ConciliacaoManualService;
import br.pucminas.lastro.dominio.StatusLancamento;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@RestController
public class LancamentoController {

    private final ConciliacaoManualService conciliacao;

    public LancamentoController(ConciliacaoManualService conciliacao) {
        this.conciliacao = conciliacao;
    }

    /** RF09 */
    @ApiResponse(responseCode = "200", description = "Lançamentos da conta que atendem aos filtros")
    @ApiResponse(responseCode = "400", description = "Filtro com valor inválido")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada")
    @GetMapping(Api.V1 + "/contas/{contaId}/lancamentos")
    public List<LancamentoResumoResponse> listar(@PathVariable long contaId,
                                                 @RequestParam(required = false) StatusLancamento status,
                                                 @RequestParam(required = false) LocalDate de,
                                                 @RequestParam(required = false) LocalDate ate) {
        return conciliacao.listar(contaId, status, de, ate).stream().map(LancamentoMapper::paraResumo).toList();
    }

    @ApiResponse(responseCode = "200", description = "Lançamento com título e sugestões")
    @ApiResponse(responseCode = "404", description = "Lançamento não encontrado")
    @GetMapping(Api.V1 + "/lancamentos/{id}")
    public LancamentoResponse detalhar(@PathVariable long id) {
        return LancamentoMapper.paraResponse(conciliacao.detalhar(id));
    }

    /** RF10 and RF11 */
    @ApiResponse(responseCode = "200", description = "Lançamento conciliado e título baixado")
    @ApiResponse(responseCode = "400", description = "Corpo inválido")
    @ApiResponse(responseCode = "404", description = "Lançamento ou título não encontrado")
    @ApiResponse(responseCode = "409", description = "O status do lançamento não permite, o título já foi baixado ou houve conflito de atualização")
    @ApiResponse(responseCode = "422", description = "O título é de outro sentido ou de outro valor")
    @PostMapping(Api.V1 + "/lancamentos/{id}/conciliar")
    public LancamentoResponse conciliar(@PathVariable long id, @Valid @RequestBody ConciliarRequest request) {
        return LancamentoMapper.paraResponse(conciliacao.conciliar(id, request.tituloId()));
    }

    /** RF12 */
    @ApiResponse(responseCode = "200", description = "Lançamento registrado sem título")
    @ApiResponse(responseCode = "400", description = "Corpo inválido")
    @ApiResponse(responseCode = "404", description = "Lançamento não encontrado")
    @ApiResponse(responseCode = "409", description = "O status do lançamento não permite")
    @PostMapping(Api.V1 + "/lancamentos/{id}/registrar-sem-titulo")
    public LancamentoResponse registrarSemTitulo(@PathVariable long id,
                                                 @Valid @RequestBody RegistrarSemTituloRequest request) {
        return LancamentoMapper.paraResponse(conciliacao.registrarSemTitulo(id, request.categoria()));
    }

    @ApiResponse(responseCode = "200", description = "Sugestões descartadas; o lançamento fica pendente")
    @ApiResponse(responseCode = "404", description = "Lançamento não encontrado")
    @ApiResponse(responseCode = "409", description = "O lançamento não está em sugestão")
    @PostMapping(Api.V1 + "/lancamentos/{id}/rejeitar-sugestoes")
    public LancamentoResponse rejeitarSugestoes(@PathVariable long id) {
        return LancamentoMapper.paraResponse(conciliacao.rejeitarSugestoes(id));
    }

    /** RF13 */
    @ApiResponse(responseCode = "200", description = "Conciliação desfeita e título reaberto")
    @ApiResponse(responseCode = "404", description = "Lançamento não encontrado")
    @ApiResponse(responseCode = "409", description = "O lançamento não está conciliado nem registrado")
    @PostMapping(Api.V1 + "/lancamentos/{id}/desfazer")
    public LancamentoResponse desfazer(@PathVariable long id) {
        return LancamentoMapper.paraResponse(conciliacao.desfazer(id));
    }

    /** RF14 */
    @ApiResponse(responseCode = "200", description = "Totais do mês")
    @ApiResponse(responseCode = "400", description = "Mês ausente ou fora do formato AAAA-MM")
    @ApiResponse(responseCode = "404", description = "Conta não encontrada")
    @GetMapping(Api.V1 + "/contas/{contaId}/resumo")
    public ResumoMesResponse resumo(@PathVariable long contaId, @RequestParam YearMonth mes) {
        return LancamentoMapper.paraResponse(conciliacao.resumir(contaId, mes));
    }
}
