package br.pucminas.chave.locacao.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** The contractual defaults of section 22.5 that belong to Locação. */
@ConfigurationProperties("chave")
record RegrasDaLocacao(int multaRescisoriaPadraoAlugueis, Encargos encargosPadrao, Analise analise, Caucao caucao) {

    record Encargos(BigDecimal multaPct, BigDecimal jurosMesPct) {
    }

    record Analise(int rendaMinimaEmAlugueis) {
    }

    record Caucao(int maximoEmAlugueis) {
    }
}
