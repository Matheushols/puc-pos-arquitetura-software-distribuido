package br.pucminas.volta.carteira.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;

/** @param saqueMinimo RN11 @param validadeCacheSaldo section 11.1, 24 h */
@ConfigurationProperties("volta.carteira")
public record CarteiraProperties(BigDecimal saqueMinimo, Duration validadeCacheSaldo) {
}
