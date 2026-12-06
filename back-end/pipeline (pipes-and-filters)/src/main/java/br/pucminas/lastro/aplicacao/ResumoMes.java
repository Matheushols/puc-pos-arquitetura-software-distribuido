package br.pucminas.lastro.aplicacao;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * RF14: how far the month of an account is reconciled.
 *
 * @param creditosConciliados sum of the credits already reconciled or recorded without a bill
 * @param debitosConciliados  sum of the debits already reconciled or recorded without a bill (negative)
 */
public record ResumoMes(YearMonth mes, BigDecimal creditosConciliados, BigDecimal debitosConciliados,
                        int conciliados, int registradosSemTitulo, int sugestoes, int pendentes) {
}
