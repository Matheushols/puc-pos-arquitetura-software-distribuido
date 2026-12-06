package br.pucminas.despacha.plugins.rotapostal;

import java.util.Map;

/** Configuration of the example store (section 10.1, origin MG). */
final class ConfiguracaoExemplo {

    static final Map<String, String> LOJA_DE_MG = Map.of(
            "ufsVizinhas", "SP,RJ,ES,BA,GO,DF",
            "tabela.LOCAL", "15.90;18.90;26.90;39.90;3.50",
            "tabela.REGIONAL", "22.90;27.50;38.90;59.90;5.00",
            "tabela.NACIONAL", "29.90;36.50;52.90;84.90;7.50");

    private ConfiguracaoExemplo() {
    }
}
