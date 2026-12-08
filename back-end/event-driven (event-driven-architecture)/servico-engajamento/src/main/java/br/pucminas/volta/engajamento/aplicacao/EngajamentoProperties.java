package br.pucminas.volta.engajamento.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneId;

/** RN14 amounts, the time zone that decides "the month" (RN15) and how long a month ranking lives in Redis. */
@ConfigurationProperties("volta.engajamento")
public record EngajamentoProperties(BigDecimal bonusIndicador, BigDecimal bonusIndicado,
                                    BigDecimal compraMinimaIndicacao, ZoneId fuso, Duration validadeRanking) {
}
