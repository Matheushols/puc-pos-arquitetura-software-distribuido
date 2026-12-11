package br.pucminas.aval.api.credito;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param taxaMensal    monthly rate of the score band (RN03); null on refusal
 * @param valorMaximo   the amount the offer may have: the requested one, or less when the instalment would pass 30% of
 *                      the income (RN05); null on refusal
 * @param versaoPolitica which version of the policy decided, so the ombudsman can answer years later
 */
public record DecisaoPolitica(ResultadoPolitica resultado, BigDecimal taxaMensal, BigDecimal valorMaximo,
                              List<String> motivos, String versaoPolitica) {
}
