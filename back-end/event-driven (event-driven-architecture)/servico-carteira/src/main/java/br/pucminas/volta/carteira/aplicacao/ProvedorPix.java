package br.pucminas.volta.carteira.aplicacao;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The PIX provider, behind a port: the MVP uses a simulated adapter; a real institution replaces it without touching
 * the withdrawal rules (section 3.2). The answer arrives later, through the PIX webhook.
 */
public interface ProvedorPix {

    /** @return the provider's id for this payment; asking again for the same withdrawal returns the same id */
    String enviar(UUID saqueId, BigDecimal valor, String chavePix);
}
