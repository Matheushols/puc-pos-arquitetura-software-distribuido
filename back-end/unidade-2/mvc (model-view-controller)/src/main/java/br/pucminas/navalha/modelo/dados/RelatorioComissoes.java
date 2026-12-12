package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/** RF13: the commissions of a month, one line per professional. */
public record RelatorioComissoes(YearMonth mes, List<String> servicos, List<ComissaoProfissional> linhas,
                                 BigDecimal totalComissoes) {
}
