package br.pucminas.volta.engajamento.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.ZoneId;

/** RN14 amounts, and the time zone that decides "the month" (RN15). */
@ConfigurationProperties("volta.engajamento")
public record EngajamentoProperties(BigDecimal bonusIndicador, BigDecimal bonusIndicado,
                                    BigDecimal compraMinimaIndicacao, ZoneId fuso) {
}
