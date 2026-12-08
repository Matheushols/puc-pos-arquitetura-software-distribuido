package br.pucminas.volta.compras.api;

import br.pucminas.volta.compras.aplicacao.RecebimentoDeWebhooks;
import br.pucminas.volta.compras.aplicacao.ResultadoDoAviso;
import br.pucminas.volta.compras.seguranca.AssinaturaDeWebhook;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * RF03. 202 and not 201: the store is not waiting for the cashback, the fraud check or the notification, only for
 * the notice to be accepted (section 15). The raw body is read as text because the signature covers its exact bytes.
 */
@RestController
public class WebhookController {

    private final RecebimentoDeWebhooks recebimento;

    public WebhookController(RecebimentoDeWebhooks recebimento) {
        this.recebimento = recebimento;
    }

    @PostMapping("/api/v1/lojas/{lojaId}/webhook")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResultadoDoAviso receber(@PathVariable UUID lojaId,
                                    @RequestHeader(name = AssinaturaDeWebhook.CABECALHO_TIMESTAMP, required = false) String timestamp,
                                    @RequestHeader(name = AssinaturaDeWebhook.CABECALHO_ASSINATURA, required = false) String assinatura,
                                    @RequestBody String corpo) {
        return recebimento.receber(lojaId, timestamp, assinatura, corpo);
    }
}
