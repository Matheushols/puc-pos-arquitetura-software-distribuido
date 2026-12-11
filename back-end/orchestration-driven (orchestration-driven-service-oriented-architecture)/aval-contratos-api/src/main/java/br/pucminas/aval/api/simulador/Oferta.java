package br.pucminas.aval.api.simulador;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * The offer shown to the customer (section 15.3). Rates are fractions: 0.0349 is 3.49% a month.
 *
 * @param valorParcela       the fixed instalment (RN08)
 * @param valorUltimaParcela the last one, which absorbs the rounding difference
 * @param validaAte          set by the flow, which owns the 72 hour deadline (RN11); null as the simulator answers
 */
public record Oferta(BigDecimal valorSolicitado, BigDecimal taxaMensal, BigDecimal taxaAnual, int parcelas,
                     BigDecimal valorParcela, BigDecimal valorUltimaParcela, BigDecimal iof, BigDecimal valorLiberado,
                     BigDecimal totalAPagar, BigDecimal jurosTotais, BigDecimal cetMensal, BigDecimal cetAnual,
                     LocalDate dataLiberacao, Instant validaAte) {

    public Oferta comValidade(Instant ate) {
        return new Oferta(valorSolicitado, taxaMensal, taxaAnual, parcelas, valorParcela, valorUltimaParcela, iof,
                valorLiberado, totalAPagar, jurosTotais, cetMensal, cetAnual, dataLiberacao, ate);
    }
}
