package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.unidade.pagamento.RespostaPagamento;
import br.pucminas.plateia.unidade.pagamento.ServicoPagamento;
import br.pucminas.plateia.unidade.config.ConfiguracaoDocumentacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** The provider's callback. The raw body is read as text, because the signature covers its exact bytes. */
@RestController
@Tag(name = "5. Provedor de pagamento", description = "Webhook assinado (seção 17)")
public class PagamentoWebhookController {

    private final ServicoPagamento pagamentos;

    public PagamentoWebhookController(ServicoPagamento pagamentos) {
        this.pagamentos = pagamentos;
    }

    @Operation(summary = "Confirmação ou recusa do pagamento",
            description = "X-Assinatura = sha256=<HMAC-SHA256 do corpo exato>. ./scripts/webhook.sh calcula e envia.",
            security = @SecurityRequirement(name = ConfiguracaoDocumentacao.PROVEDOR),
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = br.pucminas.plateia.unidade.pagamento.NotificacaoPagamento.class),
                    examples = @ExampleObject(value = "{\"idPagamento\":\"PAG-...\",\"reservaId\":\"R-...\",\"status\":\"CONFIRMADO\"}"))))
    @PostMapping("/api/v1/pagamentos/webhook")
    RespostaPagamento receber(@Parameter(hidden = true) @RequestHeader(value = Cabecalhos.ASSINATURA, required = false) String assinatura,
                              @Parameter(hidden = true) @RequestBody String corpo) {
        return pagamentos.receber(corpo, assinatura);
    }
}
