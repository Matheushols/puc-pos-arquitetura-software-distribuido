package br.pucminas.despacha.plugins.rotapostal;

import br.pucminas.despacha.spi.LeitorConfiguracao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Price per region and chargeable-weight band (up to 1, 2, 5 and 10 kg), plus a price per extra kg above 10 kg.
 * Each region comes from the configuration as {@code tabela.LOCAL = 15.90;18.90;26.90;39.90;3.50}.
 */
final class TabelaPrecos {

    static final String PREFIXO = "tabela.";
    private static final List<BigDecimal> LIMITES_DAS_FAIXAS_KG =
            List.of(new BigDecimal("1"), new BigDecimal("2"), new BigDecimal("5"), new BigDecimal("10"));
    private static final int VALORES_POR_REGIAO = LIMITES_DAS_FAIXAS_KG.size() + 1;
    private static final BigDecimal ULTIMA_FAIXA_KG = LIMITES_DAS_FAIXAS_KG.getLast();

    private final Map<Regiao, List<BigDecimal>> valores;

    private TabelaPrecos(Map<Regiao, List<BigDecimal>> valores) {
        this.valores = valores;
    }

    static TabelaPrecos ler(LeitorConfiguracao leitor) {
        Map<Regiao, List<BigDecimal>> valores = new EnumMap<>(Regiao.class);
        for (Regiao regiao : Regiao.values()) {
            valores.put(regiao, leitor.decimais(PREFIXO + regiao.name(), ";", VALORES_POR_REGIAO));
        }
        return new TabelaPrecos(valores);
    }

    BigDecimal preco(Regiao regiao, BigDecimal pesoTaxadoKg) {
        List<BigDecimal> linha = valores.get(regiao);
        for (int faixa = 0; faixa < LIMITES_DAS_FAIXAS_KG.size(); faixa++) {
            if (pesoTaxadoKg.compareTo(LIMITES_DAS_FAIXAS_KG.get(faixa)) <= 0) {
                return linha.get(faixa).setScale(2, RoundingMode.HALF_UP);
            }
        }
        // Every started kilogram above the last band is charged as a whole one.
        BigDecimal quilosAdicionais = pesoTaxadoKg.subtract(ULTIMA_FAIXA_KG).setScale(0, RoundingMode.CEILING);
        BigDecimal valorAdicional = linha.getLast().multiply(quilosAdicionais);
        return linha.get(LIMITES_DAS_FAIXAS_KG.size() - 1).add(valorAdicional).setScale(2, RoundingMode.HALF_UP);
    }
}
