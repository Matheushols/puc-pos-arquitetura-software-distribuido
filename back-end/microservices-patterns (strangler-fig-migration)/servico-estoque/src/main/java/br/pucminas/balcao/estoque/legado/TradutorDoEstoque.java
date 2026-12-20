package br.pucminas.balcao.estoque.legado;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The anticorruption layer of section 7.2: from the columns of the monolith to sale units. */
final class TradutorDoEstoque {

    private TradutorDoEstoque() {
    }

    record Movimento(String sku, int lojaId, BigDecimal quantidade, BigDecimal reservadaWeb) {
    }

    static Movimento movimento(JsonNode linha) {
        return new Movimento(linha.required("cd_ean").asText(), linha.required("cd_loja").asInt(),
                new BigDecimal(linha.required("qt_atual").asText()),
                new BigDecimal(linha.required("qt_reservada_web").asText()));
    }

    /** {@code FL_FRACIONADO = 'S'} means the stock column counts boxes. */
    static int unidadesPorCaixa(JsonNode produto) {
        return "S".equals(produto.required("fl_fracionado").asText()) ? produto.required("qt_por_caixa").asInt() : 1;
    }

    /** The column keeps 4 decimals, so 1 unit of a box of 12 comes as 0.0833: the nearest unit is the right one. */
    static int unidades(BigDecimal quantidade, int unidadesPorCaixa) {
        return quantidade.multiply(BigDecimal.valueOf(unidadesPorCaixa)).setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
