package br.pucminas.volta.compras.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * @param prazoConfirmacao        RN03: after this, the platform confirms the purchase itself
 * @param toleranciaAssinatura    how old a signed webhook may be (section 18)
 * @param limiteWebhooksPorMinuto per store, counted in memory by each instance (section 11.1)
 * @param lojasExemplo            the stores of section 16, created on start-up
 */
@ConfigurationProperties("volta.compras")
public record ComprasProperties(ZoneId fusoHorario, Duration prazoConfirmacao, Duration toleranciaAssinatura,
                                int limiteWebhooksPorMinuto, List<LojaExemplo> lojasExemplo) {

    public record LojaExemplo(UUID id, String nome, BigDecimal percentual, BigDecimal teto, String segredo) {
    }
}
