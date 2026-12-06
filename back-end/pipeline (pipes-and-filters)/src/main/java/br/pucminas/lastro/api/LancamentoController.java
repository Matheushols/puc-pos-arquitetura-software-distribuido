package br.pucminas.lastro.api;

import br.pucminas.lastro.api.dto.ConciliarRequest;
import br.pucminas.lastro.api.dto.LancamentoResponse;
import br.pucminas.lastro.api.dto.LancamentoResumoResponse;
import br.pucminas.lastro.api.dto.RegistrarSemTituloRequest;
import br.pucminas.lastro.api.dto.ResumoMesResponse;
import br.pucminas.lastro.api.mapper.LancamentoMapper;
import br.pucminas.lastro.aplicacao.ConciliacaoManualService;
import br.pucminas.lastro.dominio.StatusLancamento;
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
    @GetMapping(Api.V1 + "/contas/{contaId}/lancamentos")
    public List<LancamentoResumoResponse> listar(@PathVariable long contaId,
                                                 @RequestParam(required = false) StatusLancamento status,
                                                 @RequestParam(required = false) LocalDate de,
                                                 @RequestParam(required = false) LocalDate ate) {
        return conciliacao.listar(contaId, status, de, ate).stream().map(LancamentoMapper::paraResumo).toList();
    }

    @GetMapping(Api.V1 + "/lancamentos/{id}")
    public LancamentoResponse detalhar(@PathVariable long id) {
        return LancamentoMapper.paraResponse(conciliacao.detalhar(id));
    }

    /** RF10 and RF11 */
    @PostMapping(Api.V1 + "/lancamentos/{id}/conciliar")
    public LancamentoResponse conciliar(@PathVariable long id, @Valid @RequestBody ConciliarRequest request) {
        return LancamentoMapper.paraResponse(conciliacao.conciliar(id, request.tituloId()));
    }

    /** RF12 */
    @PostMapping(Api.V1 + "/lancamentos/{id}/registrar-sem-titulo")
    public LancamentoResponse registrarSemTitulo(@PathVariable long id,
                                                 @Valid @RequestBody RegistrarSemTituloRequest request) {
        return LancamentoMapper.paraResponse(conciliacao.registrarSemTitulo(id, request.categoria()));
    }

    @PostMapping(Api.V1 + "/lancamentos/{id}/rejeitar-sugestoes")
    public LancamentoResponse rejeitarSugestoes(@PathVariable long id) {
        return LancamentoMapper.paraResponse(conciliacao.rejeitarSugestoes(id));
    }

    /** RF13 */
    @PostMapping(Api.V1 + "/lancamentos/{id}/desfazer")
    public LancamentoResponse desfazer(@PathVariable long id) {
        return LancamentoMapper.paraResponse(conciliacao.desfazer(id));
    }

    /** RF14 */
    @GetMapping(Api.V1 + "/contas/{contaId}/resumo")
    public ResumoMesResponse resumo(@PathVariable long contaId, @RequestParam YearMonth mes) {
        return LancamentoMapper.paraResponse(conciliacao.resumir(contaId, mes));
    }
}
