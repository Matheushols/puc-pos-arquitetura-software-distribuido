package br.pucminas.volta.carteira.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** @param saqueMinimo RN11 */
@ConfigurationProperties("volta.carteira")
public record CarteiraProperties(BigDecimal saqueMinimo) {
}
