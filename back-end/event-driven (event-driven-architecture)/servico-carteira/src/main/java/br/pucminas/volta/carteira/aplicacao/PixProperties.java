package br.pucminas.volta.carteira.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param segredoWebhook       shared with the PIX provider to sign its answers
 * @param urlRetorno           where the simulated provider answers; empty means this service, on its own port
 * @param atrasoRetorno        how long the simulated provider takes to pay
 * @param intervaloEnvioMs     how often requested withdrawals are sent to the provider
 */
@ConfigurationProperties("volta.pix")
public record PixProperties(String segredoWebhook, Duration toleranciaAssinatura, String urlRetorno,
                            Duration atrasoRetorno, long intervaloEnvioMs) {
}
