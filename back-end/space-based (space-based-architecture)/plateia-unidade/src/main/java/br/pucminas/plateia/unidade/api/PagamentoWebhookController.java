package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.unidade.pagamento.RespostaPagamento;
import br.pucminas.plateia.unidade.pagamento.ServicoPagamento;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** The provider's callback. The raw body is read as text, because the signature covers its exact bytes. */
@RestController
public class PagamentoWebhookController {

    private final ServicoPagamento pagamentos;

    public PagamentoWebhookController(ServicoPagamento pagamentos) {
        this.pagamentos = pagamentos;
    }

    @PostMapping("/api/v1/pagamentos/webhook")
    RespostaPagamento receber(@RequestHeader(value = Cabecalhos.ASSINATURA, required = false) String assinatura,
                              @RequestBody String corpo) {
        return pagamentos.receber(corpo, assinatura);
    }
}
