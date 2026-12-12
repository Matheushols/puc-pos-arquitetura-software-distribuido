package br.pucminas.trilha.assinaturas.pagamento;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * @param segredoWebhook       shared secret of the HMAC signature (PAGAMENTO_WEBHOOK_SECRET)
 * @param aprovacaoAutomatica  the simulated gateway calls the webhook by itself (local environment)
 * @param urlDoWebhook         where the simulated gateway sends its answers
 * @param atrasoDoWebhook      how long the simulated gateway takes to answer
 * @param cartaoRecusado       card number the simulated gateway always refuses
 */
@ConfigurationProperties("trilha.pagamento")
public record PagamentoProperties(
        String segredoWebhook,
        @DefaultValue("true") boolean aprovacaoAutomatica,
        @DefaultValue("http://localhost:8080/api/v1/pagamentos/webhook") String urlDoWebhook,
        @DefaultValue("1s") Duration atrasoDoWebhook,
        @DefaultValue("4000000000000002") String cartaoRecusado) {
}
