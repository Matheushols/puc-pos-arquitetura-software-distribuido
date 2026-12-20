package br.pucminas.balcao.catalogo.legado;

import br.pucminas.balcao.catalogo.busca.ClasseDispensacao;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

/** The anticorruption layer of section 7.2: when the monolith goes away, only this package changes. */
final class TradutorDoProduto {

    private static final Logger LOG = LoggerFactory.getLogger(TradutorDoProduto.class);

    private TradutorDoProduto() {
    }

    static Map<String, Object> produto(JsonNode linha) {
        Map<String, Object> campos = new HashMap<>();
        campos.put("sku", linha.required("cd_ean").asText());
        campos.put("nome", linha.required("ds_produto").asText());
        campos.put("principioAtivo", linha.path("ds_principio_ativo").asText(null));
        campos.put("marca", linha.path("ds_marca").asText(null));
        campos.put("indicacoes", linha.path("ds_indicacao").asText(null));
        campos.put("classe", classe(linha.required("tp_controle").asText(), linha.required("fl_receita").asText()).name());
        campos.put("ativo", true);
        return campos;
    }

    /** An unknown code is treated as the strictest class: the product stays out of the app until someone looks. */
    static ClasseDispensacao classe(String tpControle, String flReceita) {
        return switch (tpControle) {
            case "N" -> "S".equals(flReceita) ? ClasseDispensacao.RECEITA_SIMPLES : ClasseDispensacao.LIVRE;
            case "A" -> ClasseDispensacao.ANTIMICROBIANO;
            case "C" -> ClasseDispensacao.CONTROLE_ESPECIAL;
            default -> {
                LOG.error("ALERTA: TP_CONTROLE desconhecido: {}", tpControle);
                yield ClasseDispensacao.CONTROLE_ESPECIAL;
            }
        };
    }

    /** Four decimals in the old column, rounded up to the cent by the rule of the back office. */
    static BigDecimal preco(BigDecimal vlPreco) {
        return vlPreco.setScale(2, RoundingMode.CEILING);
    }
}
