package br.pucminas.lastro.api.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

public record ResumoMesResponse(YearMonth mes, BigDecimal creditosConciliados, BigDecimal debitosConciliados,
                                int conciliados, int registradosSemTitulo, int sugestoes, int pendentes) {
}
