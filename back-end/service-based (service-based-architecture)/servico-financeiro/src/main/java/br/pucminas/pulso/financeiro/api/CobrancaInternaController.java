package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.api.dto.CobrancaInternaRequest;
import br.pucminas.pulso.financeiro.api.dto.MensalidadeResponse;
import br.pucminas.pulso.financeiro.negocio.ResultadoCobranca;
import br.pucminas.pulso.financeiro.negocio.ServicoCobranca;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The only route another service calls (section 10). Not published by the entry API: it is reachable
 * only inside the internal network. 201 when it creates the fee, 200 when the call is a repetition.
 */
@RestController
public class CobrancaInternaController {

    private final ServicoCobranca cobranca;

    public CobrancaInternaController(ServicoCobranca cobranca) {
        this.cobranca = cobranca;
    }

    @PostMapping("/interno/cobrancas")
    ResponseEntity<MensalidadeResponse> gerarPrimeiraCobranca(@Valid @RequestBody CobrancaInternaRequest pedido) {
        ResultadoCobranca resultado;
        try {
            resultado = gerar(pedido);
        } catch (DataIntegrityViolationException corrida) {
            // Two simultaneous calls for the same enrollment: the unique key decided, so this one is a repetition.
            resultado = gerar(pedido);
        }
        return ResponseEntity.status(resultado.criada() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(MensalidadeResponse.semEncargos(resultado.mensalidade()));
    }

    private ResultadoCobranca gerar(CobrancaInternaRequest pedido) {
        return cobranca.gerarPrimeiraCobranca(pedido.matriculaId(), pedido.alunoId(), pedido.valor(), pedido.vencimento());
    }
}
