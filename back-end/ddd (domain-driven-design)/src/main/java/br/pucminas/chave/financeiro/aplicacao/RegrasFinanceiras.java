package br.pucminas.chave.financeiro.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** The settings of section 22.5 that belong to Financeiro. */
@ConfigurationProperties("chave")
record RegrasFinanceiras(BigDecimal taxaAdministracaoPct, int diasUteisParaRepasse,
                         int diasDeAntecedenciaDaCobranca) {
}
