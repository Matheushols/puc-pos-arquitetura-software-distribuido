package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;
import java.util.List;

/** Section 11.3: one line of the commission report; {@code quantidades} follows the report's service columns. */
public record ComissaoProfissional(String profissional, List<Long> quantidades, BigDecimal concluidos,
                                   BigDecimal sinaisRetidos, BigDecimal base, BigDecimal percentual,
                                   BigDecimal comissao) {
}
