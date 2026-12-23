package br.coop.sol.compensacao;

import java.time.YearMonth;

public record RelatorioDeCompensacaoImportado(String distribuidora, YearMonth mes, int unidades) {
}
