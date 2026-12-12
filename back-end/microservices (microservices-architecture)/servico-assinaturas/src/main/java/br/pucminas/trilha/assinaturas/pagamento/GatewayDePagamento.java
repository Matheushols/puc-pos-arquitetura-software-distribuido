package br.pucminas.trilha.assinaturas.pagamento;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The payment gateway (actor of section 2). Charging only starts the payment: the result comes later by webhook.
 * The refund is synchronous.
 */
public interface GatewayDePagamento {

    /** @return the id of the charge at the gateway, unique, which the webhook repeats */
    String cobrar(UUID cobrancaId, BigDecimal valor, String cartao);

    void estornar(String idGateway);
}
