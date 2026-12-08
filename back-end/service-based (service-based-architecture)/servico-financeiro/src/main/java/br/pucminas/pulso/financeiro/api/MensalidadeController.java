package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.api.dto.MensalidadeResponse;
import br.pucminas.pulso.financeiro.api.dto.PagamentoManualRequest;
import br.pucminas.pulso.financeiro.api.dto.PagamentoResponse;
import br.pucminas.pulso.financeiro.dominio.OrigemPagamento;
import br.pucminas.pulso.financeiro.negocio.Relogio;
import br.pucminas.pulso.financeiro.negocio.ServicoCobranca;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/** The student's monthly fees and the front desk payment (RF13). */
@RestController
@RequestMapping("/api/v1/mensalidades")
public class MensalidadeController {

    private final ServicoCobranca cobranca;
    private final Relogio relogio;

    public MensalidadeController(ServicoCobranca cobranca, Relogio relogio) {
        this.cobranca = cobranca;
        this.relogio = relogio;
    }

    @GetMapping
    List<MensalidadeResponse> listar(@RequestParam Long alunoId) {
        return cobranca.listar(alunoId).stream()
                .map(atualizada -> MensalidadeResponse.de(atualizada.mensalidade(), atualizada.encargosHoje()))
                .toList();
    }

    @PostMapping("/{id}/pagamentos")
    ResponseEntity<PagamentoResponse> registrarPagamentoManual(@PathVariable Long id,
                                                               @Valid @RequestBody(required = false) PagamentoManualRequest pedido) {
        LocalDate pagoEm = pedido == null || pedido.pagoEm() == null ? relogio.hoje() : pedido.pagoEm();
        PagamentoResponse pagamento = PagamentoResponse.de(
                cobranca.registrarPagamento(id, pagoEm, OrigemPagamento.BALCAO, null, null));
        return ResponseEntity.created(URI.create("/api/v1/pagamentos/" + pagamento.id())).body(pagamento);
    }
}
